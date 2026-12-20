package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class TranslateImageUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(imageBytes: ByteArray): String {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = clientFactory.create(settings)
        return client.translateImage(imageBytes, settings.firstLanguage)
    }
}
