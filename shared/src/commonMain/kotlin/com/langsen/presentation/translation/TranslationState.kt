package com.langsen.presentation.translation

import com.langsen.domain.model.Deck
import com.langsen.domain.model.SpeechToTextEngine

data class TranslationState(
    val inputText: String = "",
    val translatedText: String = "",
    val history: List<com.langsen.domain.repository.TranslationHistoryItem> = emptyList(),
    val showHistorySheet: Boolean = false,
    val isTranslating: Boolean = false,
    val isImprovingText: Boolean = false,
    val selectedWord: String? = null,
    val wordTranslation: String? = null,
    val isTranslatingWord: Boolean = false,
    val showWordSheet: Boolean = false,
    val decks: List<Deck> = emptyList(),
    val error: String? = null,
    val textImprovementError: String? = null,
    val wordError: String? = null,
    val saveSuccessMessage: String? = null,
    val pendingImageBytes: ByteArray? = null,
    val pendingAudioBytes: ByteArray? = null,
    val isSpeakingAnswer: Boolean = false,
    val speakAnswerTranscript: String? = null,
    val speakAnswerError: String? = null,
    val speechToTextEngine: SpeechToTextEngine = SpeechToTextEngine.WHISPER,
    val speechLanguage: String = "German",
    val translationLanguage: String = "Persian",
    val voiceTranscriptionPreview: String = ""
)
