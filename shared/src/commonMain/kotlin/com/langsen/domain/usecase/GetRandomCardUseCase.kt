package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository

class GetRandomCardUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(deckId: Long): Card? = repo.getRandomCard(deckId)
}
