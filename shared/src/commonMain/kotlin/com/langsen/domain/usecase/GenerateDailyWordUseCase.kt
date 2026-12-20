package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.model.Card
import com.langsen.domain.model.Deck
import com.langsen.domain.repository.AISettingsRepository

class GenerateDailyWordUseCase(
    private val settingsRepository: AISettingsRepository,
    private val factory: AIClientFactory
) {
    suspend operator fun invoke(deck: Deck): Result<Card> = runCatching {
        val settings = settingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val card = factory.create(settings).generateDailyWord(deck.targetLanguage, deck.cefrLevel)
        card.copy(deckId = deck.id)
    }
}
