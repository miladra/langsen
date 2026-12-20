package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository

class UpdateCardUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(card: Card) = repo.updateCard(card)
}
