package com.langsen.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WordExplanation(
    val word: String,
    val meaning: String,
    val partOfSpeech: String,
    val grammarExplanation: String,
    val origin: String,
    val morphologicalVariations: List<String> = emptyList()
)
