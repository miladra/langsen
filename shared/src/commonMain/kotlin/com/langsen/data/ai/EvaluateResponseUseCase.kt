package com.langsen.data.ai

import com.langsen.domain.model.Deck
import com.langsen.domain.repository.AISettingsRepository

class EvaluateResponseUseCase(
    private val settingsRepository: AISettingsRepository,
    private val factory: AIClientFactory
) {
    suspend operator fun invoke(
        question: String,
        suggestedAnswer: String,
        userResponse: String,
        deck: Deck
    ): String {
        val settings = settingsRepository.getAISettings()
            ?: error("AI settings not configured")
        return factory.create(settings).evaluateResponse(
            question, suggestedAnswer, userResponse, deck.targetLanguage, deck.cefrLevel
        )
    }
}
