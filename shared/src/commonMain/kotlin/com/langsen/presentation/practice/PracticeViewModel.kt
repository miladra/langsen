package com.langsen.presentation.practice

import com.langsen.data.ai.EvaluateResponseUseCase
import com.langsen.data.ai.GenerateGrammarQuestionUseCase
import com.langsen.data.ai.GenerateQuestionUseCase
import com.langsen.domain.model.Deck
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.PracticeTtsAudio
import com.langsen.domain.model.SrsRating
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.model.WordExplanation
import com.langsen.domain.repository.DeckRepository
import com.langsen.domain.repository.PracticeHistoryRepository
import com.langsen.domain.usecase.ExplainWordMorphologicalVariationsUseCase
import com.langsen.domain.usecase.ExplainWordUseCase
import com.langsen.domain.usecase.GetNextCardUseCase
import com.langsen.domain.usecase.GetAISettingsUseCase
import com.langsen.domain.usecase.RecordReviewUseCase
import com.langsen.domain.usecase.TranscribeAudioUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PracticeViewModel(
    private val getNextCard: GetNextCardUseCase,
    private val generateQuestion: GenerateQuestionUseCase,
    private val generateGrammarQuestion: GenerateGrammarQuestionUseCase,
    private val evaluateResponse: EvaluateResponseUseCase,
    private val recordReview: RecordReviewUseCase,
    private val transcribeAudio: TranscribeAudioUseCase,
    private val explainWord: ExplainWordUseCase,
    private val explainWordMorphologicalVariations: ExplainWordMorphologicalVariationsUseCase,
    private val deckRepository: DeckRepository,
    private val practiceHistory: PracticeHistoryRepository,
    private val getAISettings: GetAISettingsUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<PracticeUiState>(PracticeUiState.LoadingCard)
    val state: StateFlow<PracticeUiState> = _state.asStateFlow()
    private var currentDeck: Deck? = null
    private var currentGrammarPattern: String? = null
    private var wordLookupId = 0
    private var wordExplanationContext = ""

    fun startSession(deckId: Long) {
        invalidateWordLookup()
        _state.value = PracticeUiState.LoadingCard
        scope.launch {
            val deck = deckRepository.getDeck(deckId)
            if (deck == null) {
                _state.value = PracticeUiState.Error("Deck not found") { startSession(deckId) }
                return@launch
            }
            currentDeck = deck
            currentGrammarPattern = null
            loadNextCardInternal(deck)
        }
    }

    fun startSession(deck: Deck) {
        invalidateWordLookup()
        _state.value = PracticeUiState.LoadingCard
        currentDeck = deck
        currentGrammarPattern = null
        loadNextCardInternal(deck)
    }

    fun startGrammarSession(deckId: Long, grammarPattern: String) {
        scope.launch {
            val deck = deckRepository.getDeck(deckId)
            if (deck == null) {
                _state.value = PracticeUiState.Error("Deck not found") { startGrammarSession(deckId, grammarPattern) }
                return@launch
            }
            startGrammarSession(deck, grammarPattern)
        }
    }

    fun startGrammarSession(deck: Deck, grammarPattern: String) {
        invalidateWordLookup()
        val normalizedPattern = grammarPattern.trim()
        if (normalizedPattern.isBlank()) {
            _state.value = PracticeUiState.Error("Please enter a grammar pattern to practice.") { startGrammarSession(deck, grammarPattern) }
            return
        }
        currentDeck = deck
        currentGrammarPattern = normalizedPattern
        _state.value = PracticeUiState.LoadingCard
        scope.launch {
            val sampleWord = if (currentDeck != null && currentDeck!!.id == deck.id) {
                val cardForSample = getNextCard(deck.id)
                cardForSample?.front ?: ""
            } else {
                ""
            }
            val questionResult = runCatching {
                val result = generateGrammarQuestion(normalizedPattern, deck, sampleWord)
                val recordId = practiceHistory.createRecord(
                    deck.id,
                    result.question,
                    result.suggestedAnswer
                )
                result to recordId
            }
            val speechToTextEngine = getAISettings()?.speechToTextEngine
                ?: SpeechToTextEngine.WHISPER
            _state.value = questionResult.fold(
                onSuccess = { (result, recordId) ->
                    PracticeUiState.QuestionReady(
                        grammarPattern = normalizedPattern,
                        questionResult = result,
                        practiceRecordId = recordId,
                        targetLanguage = deck.targetLanguage,
                        speechToTextEngine = speechToTextEngine,
                        cefrLevel = deck.cefrLevel
                    )
                },
                onFailure = { e -> PracticeUiState.Error(e.message ?: "Failed to save practice question") { startGrammarSession(deck, normalizedPattern) } }
            )
        }
    }

    fun loadNextCard() {
        val deck = currentDeck ?: return
        currentGrammarPattern = null
        loadNextCardInternal(deck)
    }

    private fun loadNextCardInternal(deck: Deck) {
        invalidateWordLookup()
        _state.value = PracticeUiState.LoadingCard
        scope.launch {
            val cardResult = runCatching { getNextCard(deck.id) }
            val card = cardResult.getOrElse { e ->
                _state.value = PracticeUiState.Error(e.message ?: "Failed to load card") { loadNextCard() }
                return@launch
            }
            if (card == null) {
                _state.value = PracticeUiState.NoCards
                return@launch
            }
            _state.value = PracticeUiState.QuestionLoading(card)
            val questionResult = runCatching {
                val result = generateQuestion(card, deck)
                val recordId = practiceHistory.createRecord(
                    deck.id,
                    result.question,
                    result.suggestedAnswer
                )
                result to recordId
            }
            val speechToTextEngine = getAISettings()?.speechToTextEngine
                ?: SpeechToTextEngine.WHISPER
            _state.value = questionResult.fold(
                onSuccess = { (result, recordId) ->
                    PracticeUiState.QuestionReady(
                        card = card,
                        grammarPattern = card.grammarPattern.takeIf { it.isNotBlank() },
                        questionResult = result,
                        practiceRecordId = recordId,
                        targetLanguage = deck.targetLanguage,
                        speechToTextEngine = speechToTextEngine,
                        cefrLevel = deck.cefrLevel
                    )
                },
                onFailure = { e -> PracticeUiState.Error(e.message ?: "Failed to save practice question") { loadNextCard() } }
            )
        }
    }

    fun onRating(rating: SrsRating) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        val card = s.card
        scope.launch {
            if (card != null) {
                runCatching { recordReview(card, rating) }
            }
            if (s.grammarPattern != null) {
                val deck = currentDeck ?: return@launch
                startGrammarSession(deck, s.grammarPattern)
            } else {
                loadNextCard()
            }
        }
    }

    fun onToggleSuggestedAnswer() {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        _state.value = s.copy(suggestedAnswerVisible = !s.suggestedAnswerVisible)
    }

    fun onUserInputChanged(input: String) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        _state.value = s.copy(userInput = input)
    }

    fun onSpeakAnswerReady(audioBytes: ByteArray) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        val deck = currentDeck ?: return
        _state.value = s.copy(isTranscribing = true, speechError = null)
        scope.launch {
            runCatching { transcribeAudio(audioBytes, deck.targetLanguage) }.fold(
                onSuccess = { transcript ->
                    updateQuestionState(s.practiceRecordId) {
                        it.copy(
                            isTranscribing = false,
                            userInput = transcript,
                            speechError = null
                        )
                    }
                },
                onFailure = { e ->
                    updateQuestionState(s.practiceRecordId) {
                        it.copy(isTranscribing = false, speechError = e.message ?: "Transcription failed")
                    }
                }
            )
        }
    }

    suspend fun getTtsAudio(recordId: Long, kind: PracticeAudioKind): PracticeTtsAudio? =
        practiceHistory.getTtsAudio(recordId, kind)

    suspend fun saveTtsAudio(recordId: Long, kind: PracticeAudioKind, audio: PracticeTtsAudio) {
        require(audio.bytes.isNotEmpty()) { "Generated speech audio is empty." }
        practiceHistory.saveTtsAudio(recordId, kind, audio)
    }

    private fun updateQuestionState(
        recordId: Long,
        transform: (PracticeUiState.QuestionReady) -> PracticeUiState.QuestionReady
    ) {
        val current = _state.value as? PracticeUiState.QuestionReady ?: return
        if (current.practiceRecordId == recordId) {
            _state.value = transform(current)
        }
    }

    fun onSpeakAnswerError(message: String) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        _state.value = s.copy(isTranscribing = false, speechError = message)
    }

    fun onTinyAsrTranscriptChanged(transcript: String) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        _state.value = s.copy(userInput = transcript, speechError = null)
    }

    fun onWordClicked(word: String, context: String) {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        val selectedWord = word.trim()
        if (selectedWord.isBlank()) return
        val lookupId = ++wordLookupId
        wordExplanationContext = context
        _state.value = s.copy(
            isExplainingWord = true,
            wordExplanation = null,
            wordExplanationError = null,
            isLoadingMorphologicalVariations = false,
            hasRequestedMorphologicalVariations = false,
            morphologicalVariationsError = null
        )
        scope.launch {
            val result = runCatching { explainWord(selectedWord, context) }
            val current = _state.value as? PracticeUiState.QuestionReady
            if (lookupId != wordLookupId || current?.practiceRecordId != s.practiceRecordId) return@launch
            _state.value = result.fold(
                onSuccess = { explanation ->
                    current.copy(
                        isExplainingWord = false,
                        wordExplanation = explanation,
                        wordExplanationError = null
                    )
                },
                onFailure = { e ->
                    current.copy(
                        isExplainingWord = false,
                        wordExplanation = null,
                        wordExplanationError = e.message ?: "Failed to explain the word"
                    )
                }
            )
        }
    }

    fun onRequestMorphologicalVariations() {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        val explanation = s.wordExplanation ?: return
        if (s.isLoadingMorphologicalVariations || explanation.morphologicalVariations.isNotEmpty()) return

        val lookupId = wordLookupId
        val recordId = s.practiceRecordId
        val context = wordExplanationContext
        _state.value = s.copy(
            isLoadingMorphologicalVariations = true,
            morphologicalVariationsError = null
        )
        scope.launch {
            val result = runCatching {
                explainWordMorphologicalVariations(
                    word = explanation.word,
                    baseForm = explanation.origin,
                    context = context
                )
            }
            val current = _state.value as? PracticeUiState.QuestionReady
            if (lookupId != wordLookupId || current?.practiceRecordId != recordId) return@launch
            _state.value = result.fold(
                onSuccess = { variations ->
                    current.copy(
                        wordExplanation = explanation.copy(morphologicalVariations = variations),
                        isLoadingMorphologicalVariations = false,
                        hasRequestedMorphologicalVariations = true,
                        morphologicalVariationsError = null
                    )
                },
                onFailure = { error ->
                    current.copy(
                        isLoadingMorphologicalVariations = false,
                        morphologicalVariationsError = error.message ?: "Failed to load morphological examples."
                    )
                }
            )
        }
    }

    fun onDismissWordExplanation() {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        invalidateWordLookup()
        _state.value = s.copy(
            wordExplanation = null,
            wordExplanationError = null,
            isLoadingMorphologicalVariations = false,
            hasRequestedMorphologicalVariations = false,
            morphologicalVariationsError = null
        )
    }

    private fun invalidateWordLookup() {
        wordLookupId++
        wordExplanationContext = ""
    }

    fun onSubmitResponse() {
        val s = _state.value as? PracticeUiState.QuestionReady ?: return
        val deck = currentDeck ?: return
        if (s.userInput.isBlank()) return
        _state.value = s.copy(feedbackState = FeedbackState.Loading)
        scope.launch {
            val result = runCatching {
                evaluateResponse(s.questionResult.question, s.questionResult.suggestedAnswer, s.userInput, deck)
            }
            val current = _state.value as? PracticeUiState.QuestionReady
            _state.value = result.fold(
                onSuccess = { feedback ->
                    current?.copy(feedbackState = FeedbackState.Ready(feedback))
                        ?: PracticeUiState.Error("Failed to evaluate") { onSubmitResponse() }
                },
                onFailure = { e ->
                    PracticeUiState.Error(e.message ?: "Failed to evaluate") { onSubmitResponse() }
                }
            )
        }
    }
}
