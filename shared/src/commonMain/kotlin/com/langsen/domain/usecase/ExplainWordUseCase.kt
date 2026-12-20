package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.model.WordExplanation
import com.langsen.domain.repository.AISettingsRepository

class ExplainWordUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(word: String, context: String): WordExplanation {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = clientFactory.create(settings)
        return client.explainWord(
            word = word,
            fullContext = context,
            wordLang = settings.firstLanguage,
            targetLang = settings.firstLanguage
        )
    }
}
