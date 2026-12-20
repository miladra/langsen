package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class TranslateWordUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(word: String, context: String): String {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = clientFactory.create(settings)
        return client.translateWord(
            word = word,
            fullContext = context,
            wordLang = settings.firstLanguage,
            targetLang = settings.secondLanguage
        )
    }
}
