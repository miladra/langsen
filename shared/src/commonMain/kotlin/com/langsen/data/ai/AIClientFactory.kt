package com.langsen.data.ai

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.AISettings
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

class AIClientFactory(private val httpClient: HttpClient) {
    fun create(settings: AISettings): AIClient {
        return when (settings.provider) {
            AIProvider.OPENAI -> OpenAIClient(httpClient, settings.apiKey, settings.model)
            AIProvider.GEMINI -> GeminiClient(httpClient, settings.apiKey, settings.model)
            AIProvider.GROQ -> GroqClient(httpClient, settings.apiKey, settings.model)
            AIProvider.OPENROUTER -> OpenRouterClient(httpClient, settings.apiKey, settings.model)
        }
    }
}

fun createHttpClient(): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}
