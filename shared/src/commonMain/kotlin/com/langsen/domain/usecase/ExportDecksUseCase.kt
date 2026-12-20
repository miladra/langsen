package com.langsen.domain.usecase

import com.langsen.data.transfer.CardDto
import com.langsen.data.transfer.DeckDto
import com.langsen.data.transfer.DeckExportDto
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ExportDecksUseCase(
    private val getDecks: GetDecksUseCase,
    private val getCards: GetCardsUseCase
) {
    private val json = Json { prettyPrint = true }

    suspend operator fun invoke(): String {
        val decks = getDecks().first()
        val dtos = decks.map { deck ->
            DeckDto(
                name = deck.name,
                targetLanguage = deck.targetLanguage,
                cefrLevel = deck.cefrLevel,
                cards = getCards(deck.id).first().map { CardDto(front = it.front, back = it.back) }
            )
        }
        return json.encodeToString(DeckExportDto(version = 1, decks = dtos))
    }
}
