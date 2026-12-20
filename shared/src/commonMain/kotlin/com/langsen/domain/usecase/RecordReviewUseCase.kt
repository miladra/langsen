package com.langsen.domain.usecase

import com.langsen.domain.model.Card
import com.langsen.domain.model.SrsRating
import com.langsen.domain.repository.CardRepository
import kotlinx.datetime.Clock

class RecordReviewUseCase(private val repo: CardRepository) {
    suspend operator fun invoke(card: Card, rating: SrsRating) {
        val now = Clock.System.now().toEpochMilliseconds()
        val newEase = when (rating) {
            SrsRating.Hard -> maxOf(1.3, card.easeFactor - 0.15)
            SrsRating.Good -> card.easeFactor
            SrsRating.Easy -> minOf(4.0, card.easeFactor + 0.1)
        }
        val newInterval = when (rating) {
            SrsRating.Hard -> maxOf(1.0, card.intervalDays * 0.5)
            SrsRating.Good -> card.intervalDays * card.easeFactor
            SrsRating.Easy -> card.intervalDays * card.easeFactor * 1.3
        }
        val dueAt = now + (newInterval * 24 * 60 * 60 * 1000).toLong()
        repo.updateSrs(card.id, newInterval, newEase, dueAt)
    }
}
