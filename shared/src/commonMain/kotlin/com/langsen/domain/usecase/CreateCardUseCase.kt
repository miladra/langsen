package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository

class CreateCardUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(deckId: Long, front: String, back: String, grammarPattern: String = ""): Card =
        repo.createCard(deckId, front, back, grammarPattern)
}
