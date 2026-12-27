package com.langsen.presentation.settings

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.ProviderCredentials
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine

data class SettingsState(
    val provider: AIProvider = AIProvider.GROQ,
    // per-provider apiKey and model, keyed by provider
    val credentialsMap: Map<AIProvider, ProviderCredentials> = emptyMap(),
    val firstLanguage: String = "English",
    val secondLanguage: String = "Persian",
    val speechEngine: SpeechEngine = SpeechEngine.DEVICE,
    val speechToTextEngine: SpeechToTextEngine = SpeechToTextEngine.WHISPER,
    val isSaving: Boolean = false,
    val savedSuccessfully: Boolean = false,
    val error: String? = null
) {
    val apiKey: String get() = credentialsMap[provider]?.apiKey ?: ""
    val model: String get() = credentialsMap[provider]?.model ?: provider.defaultModel()
}
