package com.langsen.presentation.practice

import com.langsen.domain.model.Card
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.model.WordExplanation

sealed class PracticeUiState {
    object LoadingCard : PracticeUiState()
    object NoCards : PracticeUiState()
    data class QuestionLoading(val card: Card? = null, val grammarPattern: String? = null) : PracticeUiState()
    data class QuestionReady(
        val card: Card? = null,
        val grammarPattern: String? = null,
        val questionResult: QuestionResult,
        val practiceRecordId: Long,
        val targetLanguage: String = "",
        val speechToTextEngine: SpeechToTextEngine = SpeechToTextEngine.WHISPER,
        val cefrLevel: String = "",
        val suggestedAnswerVisible: Boolean = false,
        val userInput: String = "",
        val feedbackState: FeedbackState = FeedbackState.Idle,
        val isTranscribing: Boolean = false,
        val speechError: String? = null,
        val isExplainingWord: Boolean = false,
        val wordExplanation: WordExplanation? = null,
        val wordExplanationError: String? = null,
        val isLoadingMorphologicalVariations: Boolean = false,
        val hasRequestedMorphologicalVariations: Boolean = false,
        val morphologicalVariationsError: String? = null
    ) : PracticeUiState()
    data class Error(val message: String, val retryAction: () -> Unit) : PracticeUiState()
}

sealed class FeedbackState {
    object Idle : FeedbackState()
    object Loading : FeedbackState()
    data class Ready(val feedback: String) : FeedbackState()
}
