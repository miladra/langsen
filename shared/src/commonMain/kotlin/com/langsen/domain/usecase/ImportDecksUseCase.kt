package com.langsen.domain.usecase

import com.langsen.data.transfer.DeckExportDto
import kotlinx.serialization.json.Json

class ImportDecksUseCase(
    private val createDeck: CreateDeckUseCase,
    private val createCard: CreateCardUseCase
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend operator fun invoke(jsonContent: String) {
        val export = json.decodeFromString<DeckExportDto>(jsonContent)
        export.decks.forEach { deckDto ->
            val deck = createDeck(deckDto.name, deckDto.targetLanguage, deckDto.cefrLevel)
            deckDto.cards.forEach { cardDto ->
                createCard(deck.id, cardDto.front, cardDto.back)
            }
        }
    }
}
