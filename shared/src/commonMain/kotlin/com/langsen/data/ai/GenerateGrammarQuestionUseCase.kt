package com.langsen.data.ai

import com.langsen.domain.model.Deck
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.repository.AISettingsRepository

class GenerateGrammarQuestionUseCase(
    private val settingsRepository: AISettingsRepository,
    private val factory: AIClientFactory
) {
    suspend operator fun invoke(grammarPattern: String, deck: Deck, sampleWord: String = ""): QuestionResult {
        val normalizedPattern = grammarPattern.trim()
        require(normalizedPattern.isNotBlank()) { "Grammar pattern is required" }
        val settings = settingsRepository.getAISettings()
            ?: error("AI settings not configured")
        return factory.create(settings).generateGrammarQuestion(
            grammarPattern = normalizedPattern,
            language = deck.targetLanguage,
            level = deck.cefrLevel,
            sampleWord = sampleWord.trim()
        )
    }
}
