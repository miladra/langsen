package com.langsen.domain.usecase

import com.langsen.domain.repository.CardRepository

class DeleteCardUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(cardId: Long) = repo.deleteCard(cardId)
}
