package com.langsen.domain.usecase

import com.langsen.domain.model.Deck
import com.langsen.domain.repository.DeckRepository
import kotlinx.coroutines.flow.Flow

class GetDecksUseCase(private val repo: DeckRepository) {
    operator fun invoke(): Flow<List<Deck>> = repo.getDecks()
}
