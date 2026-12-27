package com.langsen.domain.usecase

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.repository.AISettingsRepository

class SaveAISettingsUseCase(private val repo: AISettingsRepository) {
    suspend operator fun invoke(
        provider: AIProvider,
        apiKey: String,
        model: String,
        firstLanguage: String = "",
        secondLanguage: String = "",
        speechEngine: SpeechEngine = SpeechEngine.DEVICE,
        speechToTextEngine: SpeechToTextEngine = SpeechToTextEngine.WHISPER
    ) = repo.saveAISettings(provider, apiKey, model, firstLanguage, secondLanguage, speechEngine, speechToTextEngine)
}
