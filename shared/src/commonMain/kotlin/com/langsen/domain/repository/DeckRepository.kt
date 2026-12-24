package com.langsen.domain.repository

import com.langsen.domain.model.Deck
import kotlinx.coroutines.flow.Flow

interface DeckRepository {
    fun getDecks(): Flow<List<Deck>>
    suspend fun getDeck(deckId: Long): Deck?
    suspend fun createDeck(name: String, targetLanguage: String, cefrLevel: String): Deck
    suspend fun updateDeck(deck: Deck)
    suspend fun deleteDeck(deckId: Long)
}
