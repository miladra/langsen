package com.langsen.data.settings

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.AISettings
import com.langsen.domain.model.ProviderCredentials
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.domain.repository.AISettingsRepository
import com.langsen.platform.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val KEY_AI_SETTINGS = "ai_settings_v4"
private const val KEY_AI_SETTINGS_V3 = "ai_settings_v3"
private const val KEY_AI_SETTINGS_V2 = "ai_settings_v2"

@Serializable
private data class ProviderCredentialsDto(
    val apiKey: String = "",
    val model: String = ""
)

@Serializable
private data class AISettingsDto(
    val provider: String,
    val credentials: Map<String, ProviderCredentialsDto> = emptyMap(),
    val firstLanguage: String = "",
    val secondLanguage: String = "",
    val speechEngine: String = SpeechEngine.DEVICE.name,
    val speechToTextEngine: String = SpeechToTextEngine.WHISPER.name
)

class AISettingsRepositoryImpl(private val store: KeyValueStore) : AISettingsRepository {

    override suspend fun getAISettings(): AISettings? {
        store.getString(KEY_AI_SETTINGS)?.let { json ->
            val dto = runCatching { Json.decodeFromString<AISettingsDto>(json) }.getOrNull()
                ?: return null
            val provider = runCatching { AIProvider.valueOf(dto.provider) }.getOrNull()
                ?: return null
            return AISettings(
                provider = provider,
                credentials = dto.credentials.mapNotNull { (k, v) ->
                    runCatching { AIProvider.valueOf(k) }.getOrNull()?.let { it to ProviderCredentials(v.apiKey, v.model) }
                }.toMap(),
                firstLanguage = dto.firstLanguage,
                secondLanguage = dto.secondLanguage,
                speechEngine = runCatching { SpeechEngine.valueOf(dto.speechEngine) }
                    .getOrDefault(SpeechEngine.DEVICE),
                speechToTextEngine = runCatching { SpeechToTextEngine.valueOf(dto.speechToTextEngine) }
                    .getOrDefault(SpeechToTextEngine.WHISPER)
            )
        }
        return legacyReadV3()
    }

    override suspend fun saveAISettings(
        provider: AIProvider,
        apiKey: String,
        model: String,
        firstLanguage: String,
        secondLanguage: String,
        speechEngine: SpeechEngine,
        speechToTextEngine: SpeechToTextEngine
    ) {
        // Load existing credentials map so other providers' keys are preserved
        val existing = getAISettings()
        val updatedCredentials = (existing?.credentials ?: emptyMap()).toMutableMap()
        updatedCredentials[provider] = ProviderCredentials(apiKey, model)

        val dto = AISettingsDto(
            provider = provider.name,
            credentials = updatedCredentials.map { (k, v) ->
                k.name to ProviderCredentialsDto(v.apiKey, v.model)
            }.toMap(),
            firstLanguage = firstLanguage,
            secondLanguage = secondLanguage,
            speechEngine = speechEngine.name,
            speechToTextEngine = speechToTextEngine.name
        )
        store.putString(KEY_AI_SETTINGS, Json.encodeToString(dto))
        store.remove(KEY_AI_SETTINGS_V3)
        store.remove(KEY_AI_SETTINGS_V2)
        store.remove("ai_provider")
        store.remove("ai_api_key")
        store.remove("ai_model")
    }

    // Reads v3 (single apiKey/model) and migrates into per-provider credentials for the active provider
    private fun legacyReadV3(): AISettings? {
        @Serializable
        data class V3Dto(
            val provider: String,
            val apiKey: String,
            val model: String,
            val firstLanguage: String = "",
            val secondLanguage: String = ""
        )
        val json = store.getString(KEY_AI_SETTINGS_V3) ?: return legacyReadV2()
        val dto = runCatching { Json.decodeFromString<V3Dto>(json) }.getOrNull() ?: return null
        val provider = runCatching { AIProvider.valueOf(dto.provider) }.getOrNull() ?: return null
        return AISettings(
            provider = provider,
            credentials = mapOf(provider to ProviderCredentials(dto.apiKey, dto.model)),
            firstLanguage = dto.firstLanguage,
            secondLanguage = dto.secondLanguage
        )
    }

    private fun legacyReadV2(): AISettings? {
        @Serializable
        data class V2Dto(
            val provider: String,
            val apiKey: String,
            val model: String,
            val firstLanguage: String = "",
            val secondLanguage: String = ""
        )
        val json = store.getString(KEY_AI_SETTINGS_V2) ?: return legacyReadV1()
        val dto = runCatching { Json.decodeFromString<V2Dto>(json) }.getOrNull() ?: return null
        val provider = runCatching { AIProvider.valueOf(dto.provider) }.getOrNull() ?: return null
        return AISettings(
            provider = provider,
            credentials = mapOf(provider to ProviderCredentials(dto.apiKey, dto.model))
        )
    }

    private fun legacyReadV1(): AISettings? {
        val providerName = store.getString("ai_provider") ?: return null
        val apiKey = store.getString("ai_api_key") ?: return null
        val model = store.getString("ai_model") ?: return null
        val provider = runCatching { AIProvider.valueOf(providerName) }.getOrNull() ?: return null
        return AISettings(
            provider = provider,
            credentials = mapOf(provider to ProviderCredentials(apiKey, model))
        )
    }
}
