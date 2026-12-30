package com.langsen.data.ai

import com.langsen.domain.model.Card
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.model.WordExplanation
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class OpenRouterClient(
    private val httpClient: HttpClient,
    private val apiKey: String,
    private val model: String
) : AIClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun generateQuestion(card: Card, language: String, level: String): QuestionResult =
        parseQuestionResult(chatCompletion(buildQuestionPrompt(card, language, level)))

    override suspend fun generateGrammarQuestion(
        grammarPattern: String,
        language: String,
        level: String,
        sampleWord: String
    ): QuestionResult =
        parseQuestionResult(chatCompletion(buildGrammarQuestionPrompt(grammarPattern, language, level, sampleWord)))

    override suspend fun evaluateResponse(
        question: String,
        suggestedAnswer: String,
        userResponse: String,
        language: String,
        level: String
    ): String =
        chatCompletion(buildEvaluationPrompt(question, suggestedAnswer, userResponse, language, level))

    override suspend fun generateDailyWord(language: String, level: String): Card =
        parseDailyWord(chatCompletion(buildDailyWordPrompt(language, level)))

    override suspend fun translateText(text: String, toLang: String): String =
        chatCompletion(buildTranslateTextPrompt(text, toLang))

    override suspend fun improveText(text: String, language: String): String =
        chatCompletion(buildImproveTextPrompt(text, language))

    override suspend fun transcribeAudio(audioBytes: ByteArray, language: String): String {
        throw UnsupportedOperationException("OpenRouter does not provide Whisper transcription in this app. Switch the speech-to-text provider or engine in Settings.")
    }

    override suspend fun translateImage(imageBytes: ByteArray, toLang: String): String {
        val base64 = imageBytes.encodeBase64()
        val prompt = buildImageTranslationPrompt(toLang)
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")

        val requestBody = """
            {
              "model": "$model",
              "messages": [{
                "role": "user",
                "content": [
                  {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64,$base64"}},
                  {"type": "text", "text": "$prompt"}
                ]
              }]
            }
        """.trimIndent()

        val response: ChatResponse = httpClient.post("https://openrouter.ai/api/v1/chat/completions") {
            configureOpenRouterAuth()
            contentType(ContentType.Application.Json)
            setBody(requestBody)
        }.body()
        return response.choices.first().message.content
    }

    override suspend fun translateWord(
        word: String,
        fullContext: String,
        wordLang: String,
        targetLang: String
    ): String =
        chatCompletion(buildWordTranslationPrompt(word, fullContext, wordLang, targetLang))

    override suspend fun explainWord(
        word: String,
        fullContext: String,
        wordLang: String,
        targetLang: String
    ): WordExplanation =
        parseWordExplanation(chatCompletion(buildWordExplanationPrompt(word, fullContext, wordLang, targetLang)), json)

    override suspend fun generateMorphologicalVariations(
        word: String,
        baseForm: String,
        fullContext: String,
        wordLang: String
    ): List<String> =
        parseMorphologicalVariations(chatCompletion(buildMorphologicalVariationsPrompt(word)), json)

    private suspend fun chatCompletion(prompt: String): String {
        val response: ChatResponse = httpClient.post("https://openrouter.ai/api/v1/chat/completions") {
            configureOpenRouterAuth()
            contentType(ContentType.Application.Json)
            setBody(ChatRequest(model = model, messages = listOf(ChatMessage("user", prompt))))
        }.body()
        return response.choices.first().message.content
    }

    private fun HttpRequestBuilder.configureOpenRouterAuth() {
        header(HttpHeaders.Authorization, "Bearer $apiKey")
        header("HTTP-Referer", "https://github.com/miladra/langsen")
        header("X-Title", "Langsen")
    }

    private fun parseQuestionResult(raw: String): QuestionResult {
        @Serializable
        data class QR(val question: String, val suggestedAnswer: String)
        val qr = json.decodeFromString<QR>(cleanJson(raw))
        return QuestionResult(question = qr.question, suggestedAnswer = qr.suggestedAnswer)
    }

    private fun parseDailyWord(raw: String): Card {
        @Serializable
        data class DW(val front: String, val back: String)
        val dw = json.decodeFromString<DW>(cleanJson(raw))
        return Card(id = -1L, deckId = -1L, front = dw.front, back = dw.back, createdAt = 0L)
    }

    private fun cleanJson(raw: String): String = raw.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .trimEnd()
        .removeSuffix("```")
        .trim()
}

@Serializable
private data class ChatMessage(val role: String, val content: String)

@Serializable
private data class ChatRequest(val model: String, val messages: List<ChatMessage>)

@Serializable
private data class ChatChoice(val message: ChatMessage)

@Serializable
private data class ChatResponse(val choices: List<ChatChoice>)
