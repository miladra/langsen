package com.langsen.data.db

import com.langsen.CardEntity
import com.langsen.db.LangsenDb
import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList

class CardRepositoryImpl(private val db: LangsenDb) : CardRepository {

    override fun getCards(deckId: Long): Flow<List<Card>> =
        db.cardQueries.selectByDeck(deckId)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toCard() } }

    override suspend fun createCard(deckId: Long, front: String, back: String): Card =
        createCard(deckId, front, back, "")

    override suspend fun createCard(deckId: Long, front: String, back: String, grammarPattern: String): Card {
        val normalizedPattern = grammarPattern.trim()
        val now = Clock.System.now().toEpochMilliseconds()
        val id = db.cardQueries.transactionWithResult {
            db.cardQueries.insert(deckId, front, back, normalizedPattern, now)
            db.cardQueries.lastInsertId().executeAsOne()
        }
        return Card(id = id, deckId = deckId, front = front, back = back, grammarPattern = normalizedPattern, createdAt = now)
    }

    override suspend fun updateCard(card: Card) {
        db.cardQueries.update(card.front, card.back, card.grammarPattern, card.id)
    }

    override suspend fun deleteCard(cardId: Long) {
        db.cardQueries.deleteById(cardId)
    }

    override suspend fun getRandomCard(deckId: Long): Card? =
        db.cardQueries.selectRandom(deckId).executeAsOneOrNull()?.toCard()

    override suspend fun getNextDueCard(deckId: Long, nowMs: Long): Card? =
        db.cardQueries.selectNextDue(deckId, nowMs).executeAsOneOrNull()?.toCard()

    override suspend fun getFirstUnreviewedCard(deckId: Long): Card? =
        db.cardQueries.selectFirstUnreviewed(deckId).executeAsOneOrNull()?.toCard()

    override suspend fun getClosestDueCard(deckId: Long): Card? =
        db.cardQueries.selectClosestDue(deckId).executeAsOneOrNull()?.toCard()

    override suspend fun updateSrs(cardId: Long, intervalDays: Double, easeFactor: Double, dueAt: Long) {
        db.cardQueries.updateSrs(intervalDays, easeFactor, dueAt, cardId)
    }

    private fun CardEntity.toCard() = Card(
        id = id,
        deckId = deckId,
        front = front,
        back = back,
        grammarPattern = grammarPattern,
        createdAt = createdAt,
        intervalDays = intervalDays,
        easeFactor = easeFactor,
        dueAt = dueAt,
        reviewCount = reviewCount.toInt()
    )
}
