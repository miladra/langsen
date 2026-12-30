package com.langsen.domain.usecase

import com.langsen.data.ai.AIClientFactory
import com.langsen.domain.repository.AISettingsRepository

class TranscribeAudioUseCase(
    private val aiSettingsRepository: AISettingsRepository,
    private val clientFactory: AIClientFactory
) {
    suspend operator fun invoke(audioBytes: ByteArray, language: String = ""): String {
        val settings = aiSettingsRepository.getAISettings()
            ?: error("AI settings not configured")
        val client = clientFactory.create(settings)
        val normalizedLanguage = normalizeLanguage(language)
        val transcribed = client.transcribeAudio(audioBytes, normalizedLanguage)
        if (transcribed.isBlank()) error("No speech detected")
        return transcribed
    }

    private fun normalizeLanguage(language: String): String {
        val value = language.trim()
        if (value.isBlank()) return ""
        val normalized = value.lowercase().replace('_', '-')
        val mappedLanguage = when (normalized) {
            "english", "en" -> "en"
            "german", "de" -> "de"
            "spanish", "es" -> "es"
            "french", "fr" -> "fr"
            "italian", "it" -> "it"
            "portuguese", "pt" -> "pt"
            "dutch", "nl" -> "nl"
            "arabic", "ar" -> "ar"
            "japanese", "ja" -> "ja"
            "korean", "ko" -> "ko"
            "chinese", "zh" -> "zh"
            "farsi", "persian", "fa" -> "fa"
            "russian", "ru" -> "ru"
            "turkish", "tr" -> "tr"
            "polish", "pl" -> "pl"
            "swedish", "sv" -> "sv"
            else -> normalized.substringBefore('-')
        }
        return if (mappedLanguage.matches(Regex("[a-z]{2,3}"))) mappedLanguage else ""
    }
}
