package com.langsen.domain.usecase

import com.langsen.domain.repository.DeckRepository

class DeleteDeckUseCase(private val repo: DeckRepository) {
    suspend operator fun invoke(deckId: Long) = repo.deleteDeck(deckId)
}
