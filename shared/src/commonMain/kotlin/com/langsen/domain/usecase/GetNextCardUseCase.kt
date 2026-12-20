package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.repository.CardRepository
import kotlinx.datetime.Clock

class GetNextCardUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(deckId: Long): Card? {
        val now = Clock.System.now().toEpochMilliseconds()
        return repo.getNextDueCard(deckId, now)
            ?: repo.getFirstUnreviewedCard(deckId)
            ?: repo.getClosestDueCard(deckId)
    }
}
