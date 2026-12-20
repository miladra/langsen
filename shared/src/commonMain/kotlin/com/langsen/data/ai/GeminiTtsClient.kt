package com.langsen.data.ai

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.decodeBase64Bytes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val GEMINI_TTS_MODEL = "gemini-3.8-flash-lite-tts"

@Serializable
private data class GeminiTtsAnnotation(
    val type: String,
    val style: String
)

@Serializable
private data class GeminiTtsText(
    val type: String,
    val text: String,
    val annotations: List<GeminiTtsAnnotation>
)

@Serializable
private data class GeminiTtsInput(
    val type: String,
    val content: List<GeminiTtsText>
)

@Serializable
private data class GeminiTtsResponseFormat(val type: String)

@Serializable
private data class GeminiTtsVoice(val voice: String)

@Serializable
private data class GeminiTtsGenerationConfig(
    @SerialName("speech_config") val speechConfig: List<GeminiTtsVoice>
)

@Serializable
private data class GeminiTtsRequest(
    val model: String,
    val input: List<GeminiTtsInput>,
    @SerialName("response_format") val responseFormat: GeminiTtsResponseFormat,
    @SerialName("generation_config") val generationConfig: GeminiTtsGenerationConfig
)

@Serializable
private data class GeminiTtsOutputContent(
    val type: String,
    val data: String? = null
)

@Serializable
private data class GeminiTtsStep(
    val type: String,
    val content: List<GeminiTtsOutputContent> = emptyList()
)

@Serializable
private data class GeminiTtsError(val message: String)

@Serializable
private data class GeminiTtsResponse(
    val steps: List<GeminiTtsStep>? = null,
    val error: GeminiTtsError? = null
)

data class GeminiSpeechAudio(val wavData: ByteArray)

class GeminiTtsClient(private val httpClient: HttpClient) {
    suspend fun synthesize(text: String, language: String, apiKey: String): GeminiSpeechAudio {
        require(text.isNotBlank()) { "Text to speak must not be blank." }
        require(apiKey.isNotBlank()) { "A Gemini API key is required for Gemini TTS." }
        require(language.isNotBlank()) { "A target language is required for Gemini TTS." }

        val request = GeminiTtsRequest(
            model = GEMINI_TTS_MODEL,
            input = listOf(
                GeminiTtsInput(
                    type = "user_input",
                    content = listOf(
                        GeminiTtsText(
                            type = "text",
                            text = text,
                            annotations = listOf(
                                GeminiTtsAnnotation(
                                    type = "speech_metadata",
                                    style = "Speak in $language, slowly and clearly at a learner-friendly pace."
                                )
                            )
                        )
                    )
                )
            ),
            responseFormat = GeminiTtsResponseFormat(type = "audio"),
            generationConfig = GeminiTtsGenerationConfig(
                speechConfig = listOf(GeminiTtsVoice(voice = "Kore"))
            )
        )

        val response: GeminiTtsResponse = httpClient.post(
            "https://generativelanguage.googleapis.com/v1beta/interactions"
        ) {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

        response.error?.let { error("Gemini TTS API error: ${it.message}") }
        val audioData = response.steps
            ?.asSequence()
            ?.filter { it.type == "model_output" }
            ?.flatMap { it.content.asSequence() }
            ?.firstOrNull { it.type == "audio" }
            ?.data
            ?.decodeBase64Bytes()
            ?: error("Gemini TTS returned no audio.")

        require(
            audioData.size >= 44 &&
                audioData.copyOfRange(0, 4).decodeToString() == "RIFF" &&
                audioData.copyOfRange(8, 12).decodeToString() == "WAVE"
        ) {
            "Gemini TTS returned an invalid WAV audio file."
        }
        return GeminiSpeechAudio(audioData)
    }
}
