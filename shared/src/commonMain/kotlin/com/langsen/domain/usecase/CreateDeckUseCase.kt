package com.langsen.domain.usecase

import com.langsen.domain.model.Deck
import com.langsen.domain.repository.DeckRepository

class CreateDeckUseCase(private val repo: DeckRepository) {
    suspend operator fun invoke(name: String, targetLanguage: String, cefrLevel: String): Deck =
        repo.createDeck(name, targetLanguage, cefrLevel)
}
