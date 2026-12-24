package com.langsen.domain.usecase

import com.langsen.domain.model.Deck
import com.langsen.domain.repository.DeckRepository
import com.langsen.domain.model.CefrLevel

class UpdateDeckUseCase(private val repo: DeckRepository) {
    suspend operator fun invoke(deck: Deck) =
        repo.updateDeck(deck.copy(cefrLevel = CefrLevel.normalize(deck.cefrLevel)))
}
