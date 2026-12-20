package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow

class GetCardsUseCase(private val repo: CardRepository) {
    operator fun invoke(deckId: Long): Flow<List<Card>> = repo.getCards(deckId)
}
