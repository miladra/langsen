package com.langsen.presentation.settings

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.ProviderCredentials
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.usecase.GetAISettingsUseCase
import com.langsen.domain.usecase.SaveAISettingsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val getAISettings: GetAISettingsUseCase,
    private val saveAISettings: SaveAISettingsUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        scope.launch {
            getAISettings()?.let { settings ->
                _state.update {
                    it.copy(
                        provider = settings.provider,
                        credentialsMap = settings.credentials,
                        firstLanguage = settings.firstLanguage.ifBlank { "English" },
                        secondLanguage = settings.secondLanguage.ifBlank { "Persian" },
                        speechEngine = settings.speechEngine,
                        speechToTextEngine = settings.speechToTextEngine
                    )
                }
            } ?: _state.update {
                it.copy(
                    provider = AIProvider.GROQ,
                    firstLanguage = "English",
                    secondLanguage = "Persian"
                )
            }
        }
    }

    fun onProviderChanged(provider: AIProvider) = _state.update { it.copy(provider = provider) }

    fun onApiKeyChanged(key: String) = _state.update { s ->
        val updated = s.credentialsMap.toMutableMap()
        updated[s.provider] = ProviderCredentials(apiKey = key, model = s.model)
        s.copy(credentialsMap = updated)
    }

    fun onModelChanged(model: String) = _state.update { s ->
        val updated = s.credentialsMap.toMutableMap()
        updated[s.provider] = ProviderCredentials(apiKey = s.apiKey, model = model)
        s.copy(credentialsMap = updated)
    }

    fun onFirstLanguageChanged(lang: String) = _state.update { it.copy(firstLanguage = lang) }
    fun onSecondLanguageChanged(lang: String) = _state.update { it.copy(secondLanguage = lang) }
    fun onSpeechEngineChanged(engine: SpeechEngine) = _state.update { it.copy(speechEngine = engine) }
    fun onSpeechToTextEngineChanged(engine: SpeechToTextEngine) =
        _state.update { it.copy(speechToTextEngine = engine) }

    fun onSave() {
        val s = _state.value
        if (s.apiKey.isBlank() || s.model.isBlank()) return
        _state.update { it.copy(isSaving = true, error = null) }
        scope.launch {
            runCatching {
                saveAISettings(
                    s.provider,
                    s.apiKey.trim(),
                    s.model.trim(),
                    s.firstLanguage.trim(),
                    s.secondLanguage.trim(),
                    s.speechEngine,
                    s.speechToTextEngine
                )
            }.fold(
                onSuccess = { _state.update { it.copy(isSaving = false, savedSuccessfully = true) } },
                onFailure = { e ->
                    _state.update { it.copy(isSaving = false, error = e.message ?: "Failed to save settings") }
                }
            )
        }
    }
}
