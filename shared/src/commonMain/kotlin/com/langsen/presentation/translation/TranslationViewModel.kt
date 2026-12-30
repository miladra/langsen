package com.langsen.presentation.translation

import com.langsen.domain.usecase.CreateCardUseCase
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.usecase.GetAISettingsUseCase
import com.langsen.domain.usecase.ImproveTextUseCase
import com.langsen.domain.usecase.TranscribeAudioUseCase
import com.langsen.domain.usecase.TranslateImageUseCase
import com.langsen.domain.usecase.TranslateTextUseCase
import com.langsen.domain.usecase.TranslateVoiceUseCase
import com.langsen.domain.usecase.TranslateWordUseCase
import com.langsen.domain.repository.DeckRepository
import com.langsen.domain.repository.TranslationHistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TranslationViewModel(
    private val translateText: TranslateTextUseCase,
    private val translateWord: TranslateWordUseCase,
    private val deckRepository: DeckRepository,
    private val createCard: CreateCardUseCase,
    private val translateImage: TranslateImageUseCase,
    private val translateVoice: TranslateVoiceUseCase,
    private val transcribeAudio: TranscribeAudioUseCase,
    private val translationHistoryRepository: TranslationHistoryRepository,
    private val getAISettings: GetAISettingsUseCase,
    private val improveText: ImproveTextUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(TranslationState())
    val state: StateFlow<TranslationState> = _state.asStateFlow()

    init {
        scope.launch {
            val settings = getAISettings()
            _state.update {
                it.copy(
                    speechToTextEngine = settings?.speechToTextEngine ?: SpeechToTextEngine.WHISPER,
                    translationLanguage = settings?.secondLanguage?.ifBlank { "Persian" } ?: "Persian"
                )
            }
        }
        scope.launch {
            deckRepository.getDecks().collect { decks ->
                _state.update { it.copy(decks = decks) }
            }
        }
        scope.launch {
            _state.update { it.copy(history = translationHistoryRepository.getHistory()) }
        }
    }

    fun onInputChanged(text: String) = _state.update {
        it.copy(inputText = text, textImprovementError = null)
    }

    fun onClearInput() = _state.update {
        it.copy(inputText = "", voiceTranscriptionPreview = "", textImprovementError = null)
    }

    fun onImproveText() {
        val current = _state.value
        val text = current.inputText.trim()
        if (
            text.isBlank() ||
            current.isImprovingText ||
            current.isTranslating ||
            current.voiceTranscriptionPreview.isNotBlank()
        ) return

        _state.update { it.copy(isImprovingText = true, textImprovementError = null) }
        scope.launch {
            runCatching { improveText(text, current.speechLanguage) }.fold(
                onSuccess = { improvedText ->
                    _state.update {
                        if (it.inputText.trim() == text) {
                            it.copy(inputText = improvedText, isImprovingText = false)
                        } else {
                            it.copy(
                                isImprovingText = false,
                                textImprovementError = "Text changed before the improvement finished. Try again."
                            )
                        }
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            isImprovingText = false,
                            textImprovementError = error.message ?: "Could not improve text"
                        )
                    }
                }
            )
        }
    }

    fun onSpeechLanguageChanged(language: String) =
        _state.update { it.copy(speechLanguage = language) }

    fun refreshSpeechSettings() {
        scope.launch {
            val settings = getAISettings()
            _state.update {
                it.copy(
                    speechToTextEngine = settings?.speechToTextEngine ?: SpeechToTextEngine.WHISPER,
                    translationLanguage = settings?.secondLanguage?.ifBlank { "Persian" } ?: "Persian"
                )
            }
        }
    }

    fun onTinyAsrTranscriptionProgress(text: String) =
        _state.update { it.copy(voiceTranscriptionPreview = text) }

    fun onTinyAsrTranscriptionFinished(text: String) {
        val currentInput = _state.value.inputText
        val combinedText = if (currentInput.isBlank()) {
            text
        } else {
            "${currentInput.trimEnd()}\n$text"
        }
        _state.update {
            it.copy(inputText = combinedText, voiceTranscriptionPreview = "", error = null)
        }
    }

    fun onTinyAsrTranscriptionError(message: String) =
        _state.update { it.copy(voiceTranscriptionPreview = "", error = message) }

    fun onTranslate() {
        val text = _state.value.inputText.trim()
        if (text.isBlank()) return
        _state.update { it.copy(isTranslating = true, error = null, translatedText = "", pendingImageBytes = null, pendingAudioBytes = null) }
        scope.launch {
            runCatching { translateText(text) }.fold(
                onSuccess = { result ->
                    _state.update { it.copy(isTranslating = false, translatedText = result) }
                    translationHistoryRepository.addTranslation(text, result)
                    _state.update { it.copy(history = translationHistoryRepository.getHistory()) }
                },
                onFailure = { e ->
                    _state.update { it.copy(isTranslating = false, error = e.message ?: "Translation failed") }
                }
            )
        }
    }

    fun onHistoryItemClicked(item: com.langsen.domain.repository.TranslationHistoryItem) {
        _state.update { it.copy(inputText = item.sourceText, translatedText = item.translatedText, showHistorySheet = false) }
    }

    fun onRemoveHistoryItem(item: com.langsen.domain.repository.TranslationHistoryItem) {
        scope.launch {
            translationHistoryRepository.removeTranslation(item)
            _state.update { it.copy(history = translationHistoryRepository.getHistory()) }
        }
    }

    fun onClearHistory() {
        scope.launch {
            translationHistoryRepository.clear()
            _state.update { it.copy(history = emptyList()) }
        }
    }

    fun onToggleHistory() {
        _state.update { it.copy(showHistorySheet = !it.showHistorySheet) }
    }

    fun onWordTapped(word: String) {
        val context = _state.value.translatedText
        _state.update {
            it.copy(
                selectedWord = word,
                wordTranslation = null,
                wordError = null,
                isTranslatingWord = true,
                showWordSheet = true
            )
        }
        scope.launch {
            runCatching { translateWord(word, context) }.fold(
                onSuccess = { result ->
                    _state.update { it.copy(isTranslatingWord = false, wordTranslation = result) }
                },
                onFailure = { e ->
                    _state.update { it.copy(isTranslatingWord = false, wordError = e.message ?: "Word translation failed") }
                }
            )
        }
    }

    fun onDismissWordSheet() = _state.update {
        it.copy(
            showWordSheet = false,
            selectedWord = null,
            wordTranslation = null,
            wordError = null,
            isSpeakingAnswer = false,
            speakAnswerTranscript = null,
            speakAnswerError = null
        )
    }

    fun onSpeakAnswerReady(audioBytes: ByteArray) {
        _state.update { it.copy(isSpeakingAnswer = true, speakAnswerTranscript = null, speakAnswerError = null) }
        val language = _state.value.speechLanguage
        scope.launch {
            runCatching { transcribeAudio(audioBytes, language) }.fold(
                onSuccess = { transcript ->
                    _state.update { it.copy(isSpeakingAnswer = false, speakAnswerTranscript = transcript) }
                },
                onFailure = { e ->
                    _state.update { it.copy(isSpeakingAnswer = false, speakAnswerError = e.message ?: "Could not transcribe speech") }
                }
            )
        }
    }

    fun onTinyAsrAnswerTranscribed(transcript: String) {
        _state.update {
            it.copy(
                isSpeakingAnswer = false,
                speakAnswerTranscript = transcript,
                speakAnswerError = null
            )
        }
    }

    fun onTinyAsrAnswerProgress(transcript: String) {
        _state.update { it.copy(speakAnswerTranscript = transcript, speakAnswerError = null) }
    }

    fun onTinyAsrAnswerError(message: String) {
        _state.update { it.copy(isSpeakingAnswer = false, speakAnswerError = message) }
    }

    fun onSaveCard(deckId: Long) {
        val s = _state.value
        val word = s.selectedWord ?: return
        val translation = s.wordTranslation ?: return
        scope.launch {
            runCatching { createCard(deckId, word, translation) }.fold(
                onSuccess = {
                    val deckName = s.decks.find { it.id == deckId }?.name ?: "selected deck"
                    _state.update {
                        it.copy(
                            showWordSheet = false,
                            selectedWord = null,
                            wordTranslation = null,
                            saveSuccessMessage = "Saved to $deckName"
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(wordError = e.message ?: "Failed to save card") }
                }
            )
        }
    }

    fun onSaveMessageShown() = _state.update { it.copy(saveSuccessMessage = null) }

    fun onOcrTextReceived(text: String) = onInputChanged(text)

    fun onImageCapturedForTranslation(imageBytes: ByteArray) {
        _state.update { it.copy(isTranslating = true, error = null, translatedText = "", pendingImageBytes = imageBytes, pendingAudioBytes = null) }
        scope.launch {
            runCatching { translateImage(imageBytes) }.fold(
                onSuccess = { result ->
                    val source = _state.value.inputText.trim()
                    _state.update { it.copy(isTranslating = false, translatedText = result, pendingImageBytes = null) }
                    if (source.isNotBlank()) {
                        translationHistoryRepository.addTranslation(source, result)
                        _state.update { it.copy(history = translationHistoryRepository.getHistory()) }
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isTranslating = false, error = e.message ?: "Image translation failed") }
                }
            )
        }
    }

    fun onVoiceRecordingReady(audioBytes: ByteArray) {
        _state.update { it.copy(isTranslating = true, error = null, translatedText = "", pendingAudioBytes = audioBytes, pendingImageBytes = null) }
        val language = _state.value.speechLanguage
        scope.launch {
            runCatching { transcribeAudio(audioBytes, language) }.fold(
                onSuccess = { transcript ->
                    val currentInput = _state.value.inputText
                    val combinedText = if (currentInput.isBlank()) {
                        transcript
                    } else {
                        "${currentInput.trimEnd()}\n$transcript"
                    }
                    _state.update {
                        it.copy(
                            isTranslating = false,
                            inputText = combinedText,
                            translatedText = "",
                            pendingAudioBytes = null
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isTranslating = false, error = e.message ?: "Voice transcription failed") }
                }
            )
        }
    }

    fun onRetry() {
        val s = _state.value
        when {
            s.pendingImageBytes != null -> onImageCapturedForTranslation(s.pendingImageBytes)
            s.pendingAudioBytes != null -> onVoiceRecordingReady(s.pendingAudioBytes)
            else -> onTranslate()
        }
    }
}
