package com.langsen.domain.model

private const val DEFAULT_GROQ_MODEL = "openai/gpt-oss-20b"
private const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash-lite"
private const val DEFAULT_OPENROUTER_MODEL = "openrouter/free"
private const val DEFAULT_FIRST_LANGUAGE = "English"
private const val DEFAULT_SECOND_LANGUAGE = "Persian"

enum class SpeechEngine {
    DEVICE,
    GEMINI
}

enum class SpeechToTextEngine {
    WHISPER,
    TINYASR
}

enum class AIProvider {
    OPENAI,
    GEMINI,
    GROQ,
    OPENROUTER;

    fun defaultModel(): String = when (this) {
        OPENAI -> ""
        GEMINI -> DEFAULT_GEMINI_MODEL
        GROQ -> DEFAULT_GROQ_MODEL
        OPENROUTER -> DEFAULT_OPENROUTER_MODEL
    }
}

data class ProviderCredentials(
    val apiKey: String = "",
    val model: String = ""
)

data class AISettings(
    val provider: AIProvider,
    val credentials: Map<AIProvider, ProviderCredentials> = emptyMap(),
    val firstLanguage: String = DEFAULT_FIRST_LANGUAGE,
    val secondLanguage: String = DEFAULT_SECOND_LANGUAGE,
    val speechEngine: SpeechEngine = SpeechEngine.DEVICE,
    val speechToTextEngine: SpeechToTextEngine = SpeechToTextEngine.WHISPER
) {
    val apiKey: String get() = credentials[provider]?.apiKey ?: ""
    val model: String get() = credentials[provider]?.model ?: provider.defaultModel()
}
