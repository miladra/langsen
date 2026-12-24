package com.langsen.presentation.practicehistory

import com.langsen.data.ai.TextToSpeechService
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.repository.PracticeHistoryRepository
import com.langsen.domain.usecase.ExplainWordMorphologicalVariationsUseCase
import com.langsen.domain.usecase.ExplainWordUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PracticeHistoryViewModel(
    private val practiceHistory: PracticeHistoryRepository,
    private val speech: TextToSpeechService,
    private val explainWord: ExplainWordUseCase,
    private val explainWordMorphologicalVariations: ExplainWordMorphologicalVariationsUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(PracticeHistoryState())
    val state: StateFlow<PracticeHistoryState> = _state.asStateFlow()
    private var wordLookupId = 0
    private var wordExplanationContext = ""

    fun load(deckId: Long) {
        wordLookupId++
        wordExplanationContext = ""
        _state.update {
            it.copy(
                isLoading = true,
                error = null,
                wordExplanationRecordId = null,
                selectedWord = null,
                wordExplanation = null,
                isExplainingWord = false,
                wordExplanationError = null,
                isLoadingMorphologicalVariations = false,
                hasRequestedMorphologicalVariations = false,
                morphologicalVariationsError = null
            )
        }
        scope.launch {
            practiceHistory.observeByDeck(deckId)
                .catch { error ->
                    _state.update {
                        it.copy(isLoading = false, error = error.message ?: "Could not load practice history.")
                    }
                }
                .collect { records ->
                    _state.update { it.copy(isLoading = false, records = records, error = null) }
                }
        }
    }

    fun onWordClicked(recordId: Long, word: String, context: String) {
        val selectedWord = word.trim()
        if (selectedWord.isBlank()) return

        val lookupId = ++wordLookupId
        wordExplanationContext = context
        _state.update {
            it.copy(
                wordExplanationRecordId = recordId,
                selectedWord = selectedWord,
                wordExplanation = null,
                isExplainingWord = true,
                wordExplanationError = null,
                isLoadingMorphologicalVariations = false,
                hasRequestedMorphologicalVariations = false,
                morphologicalVariationsError = null
            )
        }
        scope.launch {
            val result = runCatching { explainWord(selectedWord, context) }
            if (lookupId != wordLookupId) return@launch
            _state.update { state ->
                result.fold(
                    onSuccess = { explanation ->
                        state.copy(
                            wordExplanation = explanation,
                            isExplainingWord = false,
                            wordExplanationError = null
                        )
                    },
                    onFailure = { error ->
                        state.copy(
                            wordExplanation = null,
                            isExplainingWord = false,
                            wordExplanationError = error.message ?: "Failed to explain the word."
                        )
                    }
                )
            }
        }
    }

    fun onRequestMorphologicalVariations() {
        val current = _state.value
        val explanation = current.wordExplanation ?: return
        if (current.isLoadingMorphologicalVariations || explanation.morphologicalVariations.isNotEmpty()) return

        val lookupId = wordLookupId
        val context = wordExplanationContext
        _state.update {
            it.copy(
                isLoadingMorphologicalVariations = true,
                morphologicalVariationsError = null
            )
        }
        scope.launch {
            val result = runCatching {
                explainWordMorphologicalVariations(
                    word = explanation.word,
                    baseForm = explanation.origin,
                    context = context
                )
            }
            if (lookupId != wordLookupId) return@launch
            _state.update { state ->
                if (state.wordExplanation != explanation) return@update state
                result.fold(
                    onSuccess = { variations ->
                        state.copy(
                            wordExplanation = explanation.copy(morphologicalVariations = variations),
                            isLoadingMorphologicalVariations = false,
                            hasRequestedMorphologicalVariations = true,
                            morphologicalVariationsError = null
                        )
                    },
                    onFailure = { error ->
                        state.copy(
                            isLoadingMorphologicalVariations = false,
                            morphologicalVariationsError = error.message ?: "Failed to load morphological examples."
                        )
                    }
                )
            }
        }
    }

    fun onDismissWordExplanation() {
        wordLookupId++
        wordExplanationContext = ""
        _state.update {
            it.copy(
                wordExplanationRecordId = null,
                selectedWord = null,
                wordExplanation = null,
                isExplainingWord = false,
                wordExplanationError = null,
                isLoadingMorphologicalVariations = false,
                hasRequestedMorphologicalVariations = false,
                morphologicalVariationsError = null
            )
        }
    }

    fun onDeleteRecord(recordId: Long) {
        if (_state.value.playingRecordId == recordId) stopPlayback()
        if (_state.value.wordExplanationRecordId == recordId) onDismissWordExplanation()
        _state.update { it.copy(error = null) }
        scope.launch {
            try {
                practiceHistory.deleteRecord(recordId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(error = error.message ?: "Could not delete the practice record.")
                }
            }
        }
    }

    fun toggleRecording(recordId: Long, kind: PracticeAudioKind) {
        if (_state.value.playingRecordId == recordId && _state.value.playingAudioKind == kind) {
            stopPlayback()
            return
        }

        _state.update { it.copy(error = null) }
        scope.launch {
            try {
                val audio = practiceHistory.getTtsAudio(recordId, kind)
                    ?: error("No saved speech audio exists for this text.")
                speech.playRecording(audio.bytes)
                _state.update {
                    it.copy(playingRecordId = recordId, playingAudioKind = kind, error = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        playingRecordId = null,
                        playingAudioKind = null,
                        error = error.message ?: "Could not play the saved recording."
                    )
                }
            }
        }
    }

    fun stopPlayback() {
        speech.stop()
        _state.update { it.copy(playingRecordId = null, playingAudioKind = null) }
    }

    fun onPlaybackFinished(recordId: Long, kind: PracticeAudioKind) {
        _state.update {
            if (it.playingRecordId == recordId && it.playingAudioKind == kind) {
                it.copy(playingRecordId = null, playingAudioKind = null)
            } else {
                it
            }
        }
    }
}
