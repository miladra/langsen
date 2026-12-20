package com.langsen.domain.repository

import com.langsen.domain.model.Card
import kotlinx.coroutines.flow.Flow

interface CardRepository {
    fun getCards(deckId: Long): Flow<List<Card>>
    suspend fun createCard(deckId: Long, front: String, back: String): Card
    suspend fun createCard(deckId: Long, front: String, back: String, grammarPattern: String): Card
    suspend fun updateCard(card: Card)
    suspend fun deleteCard(cardId: Long)
    suspend fun getRandomCard(deckId: Long): Card?
    suspend fun getNextDueCard(deckId: Long, nowMs: Long): Card?
    suspend fun getFirstUnreviewedCard(deckId: Long): Card?
    suspend fun getClosestDueCard(deckId: Long): Card?
    suspend fun updateSrs(cardId: Long, intervalDays: Double, easeFactor: Double, dueAt: Long)
}
