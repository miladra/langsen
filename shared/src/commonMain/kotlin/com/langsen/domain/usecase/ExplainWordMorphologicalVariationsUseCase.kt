package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class ExplainWordMorphologicalVariationsUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(word: String, baseForm: String, context: String): List<String> {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        return clientFactory.create(settings).generateMorphologicalVariations(
            word = word,
            baseForm = baseForm,
            fullContext = context,
            wordLang = settings.firstLanguage
        )
    }
}
