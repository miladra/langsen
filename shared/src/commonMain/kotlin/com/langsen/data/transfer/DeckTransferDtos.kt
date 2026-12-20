package com.langsen.data.transfer

import kotlinx.serialization.Serializable

@Serializable
data class DeckExportDto(
    val version: Int = 1,
    val decks: List<DeckDto>
)

@Serializable
data class DeckDto(
    val name: String,
    val targetLanguage: String,
    val cefrLevel: String,
    val cards: List<CardDto>
)

@Serializable
data class CardDto(
    val front: String,
    val back: String
)
