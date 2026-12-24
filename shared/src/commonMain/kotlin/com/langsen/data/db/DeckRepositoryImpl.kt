package com.langsen.data.db

import com.langsen.DeckEntity
import com.langsen.db.LangsenDb
import com.langsen.domain.model.Deck
import com.langsen.domain.repository.DeckRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList

class DeckRepositoryImpl(private val db: LangsenDb) : DeckRepository {

    override fun getDecks(): Flow<List<Deck>> =
        db.deckQueries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDeck() } }

    override suspend fun getDeck(deckId: Long): Deck? =
        db.deckQueries.selectById(deckId).executeAsOneOrNull()?.toDeck()

    override suspend fun createDeck(name: String, targetLanguage: String, cefrLevel: String): Deck {
        val now = Clock.System.now().toEpochMilliseconds()
        val id = db.deckQueries.transactionWithResult {
            db.deckQueries.insert(name, targetLanguage, cefrLevel, now)
            db.deckQueries.lastInsertId().executeAsOne()
        }
        return Deck(id = id, name = name, targetLanguage = targetLanguage, cefrLevel = cefrLevel, createdAt = now)
    }

    override suspend fun updateDeck(deck: Deck) {
        db.deckQueries.updateById(deck.name, deck.targetLanguage, deck.cefrLevel, deck.id)
    }

    override suspend fun deleteDeck(deckId: Long) {
        db.deckQueries.deleteById(deckId)
    }

    private fun DeckEntity.toDeck() = Deck(
        id = id, name = name, targetLanguage = targetLanguage,
        cefrLevel = cefrLevel, createdAt = createdAt
    )
}
