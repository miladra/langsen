package com.langsen.data.ai

import com.langsen.domain.model.Card
import com.langsen.domain.model.Deck
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.repository.AISettingsRepository

class GenerateQuestionUseCase(
    private val settingsRepository: AISettingsRepository,
    private val factory: AIClientFactory
) {
    suspend operator fun invoke(card: Card, deck: Deck): QuestionResult {
        val settings = settingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = factory.create(settings)
        return if (card.grammarPattern.isNotBlank()) {
            client.generateGrammarQuestion(
                grammarPattern = card.grammarPattern,
                language = deck.targetLanguage,
                level = deck.cefrLevel,
                sampleWord = card.front.ifBlank { card.back }
            )
        } else {
            client.generateQuestion(card, deck.targetLanguage, deck.cefrLevel)
        }
    }
}
