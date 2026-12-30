package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class ImproveTextUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(text: String, language: String): String {
        val source = text.trim()
        require(source.isNotEmpty()) { "Enter text before improving it." }
        val targetLanguage = language.trim()
        require(targetLanguage.isNotEmpty()) { "Select a language before improving text." }

        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val improvedText = clientFactory.create(settings).improveText(source, targetLanguage).trim()
        if (improvedText.isBlank()) error("The AI returned no improved text.")
        return improvedText
    }
}
