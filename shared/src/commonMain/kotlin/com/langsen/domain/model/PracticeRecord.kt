package com.langsen.domain.model

data class PracticeRecord(
    val id: Long,
    val deckId: Long,
    val question: String,
    val suggestedAnswer: String,
    val hasQuestionAudio: Boolean,
    val hasSuggestedAnswerAudio: Boolean,
    val createdAt: Long
)

data class PracticeTtsAudio(
    val bytes: ByteArray,
    val engine: SpeechEngine
)

enum class PracticeAudioKind {
    QUESTION,
    SUGGESTED_ANSWER
}
