package com.langsen.domain.repository

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.AISettings
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine

interface AISettingsRepository {
    suspend fun getAISettings(): AISettings?
    suspend fun saveAISettings(
        provider: AIProvider,
        apiKey: String,
        model: String,
        firstLanguage: String,
        secondLanguage: String,
        speechEngine: SpeechEngine,
        speechToTextEngine: SpeechToTextEngine
    )
}
