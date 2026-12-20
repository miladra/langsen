package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class TranslateVoiceUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(audioBytes: ByteArray): String {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = clientFactory.create(settings)
        val transcribed = client.transcribeAudio(audioBytes, "")
        if (transcribed.isBlank()) error("No speech detected")
        return client.translateText(transcribed, settings.firstLanguage)
    }
}
