package com.langsen.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WordExplanation(
    val word: String,
    val meaning: String,
    val grammarExplanation: String,
    val origin: String,
    val mentalShortcuts: String = "",
    val memoryTricks: String = "",
    val commonPitfalls: String = "",
    val morphologicalVariations: List<String> = emptyList()
)
