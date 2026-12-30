package com.langsen.data.ai

import com.langsen.domain.model.Card
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.model.WordExplanation
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class OpenAIClient(
    private val httpClient: HttpClient,
    private val apiKey: String,
    private val model: String
) : AIClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun generateQuestion(card: Card, language: String, level: String): QuestionResult {
        val prompt = buildQuestionPrompt(card, language, level)
        val response = chatCompletion(prompt)
        return parseQuestionResult(response)
    }

    override suspend fun generateGrammarQuestion(
        grammarPattern: String,
        language: String,
        level: String,
        sampleWord: String
    ): QuestionResult {
        val prompt = buildGrammarQuestionPrompt(grammarPattern, language, level, sampleWord)
        val response = chatCompletion(prompt)
        return parseQuestionResult(response)
    }

    override suspend fun evaluateResponse(
        question: String, suggestedAnswer: String, userResponse: String,
        language: String, level: String
    ): String {
        val prompt = buildEvaluationPrompt(question, suggestedAnswer, userResponse, language, level)
        return chatCompletion(prompt)
    }

    override suspend fun generateDailyWord(language: String, level: String): Card {
        val prompt = buildDailyWordPrompt(language, level)
        val raw = chatCompletion(prompt)
        return parseDailyWord(raw)
    }

    override suspend fun translateText(text: String, toLang: String): String {
        val prompt = buildTranslateTextPrompt(text, toLang)
        return chatCompletion(prompt)
    }

    override suspend fun improveText(text: String, language: String): String =
        chatCompletion(buildImproveTextPrompt(text, language))

    override suspend fun transcribeAudio(audioBytes: ByteArray, language: String): String {
        @Serializable
        data class TranscriptionResponse(val text: String)

        val response: TranscriptionResponse = httpClient.submitFormWithBinaryData(
            url = "https://api.openai.com/v1/audio/transcriptions",
            formData = formData {
                append("model", "whisper-1")
                append("file", audioBytes, Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=\"audio.m4a\"")
                    append(HttpHeaders.ContentType, "audio/m4a")
                })
                if (language.isNotBlank()) {
                    append("language", language)
                }
            }
        ) {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
        }.body()
        return response.text
    }

    override suspend fun translateImage(imageBytes: ByteArray, toLang: String): String {
        val base64 = imageBytes.encodeBase64()
        val requestBody = """
            {
              "model": "$model",
              "messages": [{
                "role": "user",
                "content": [
                  {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64,$base64"}},
                  {"type": "text", "text": "${buildImageTranslationPrompt(toLang)}"}
                ]
              }]
            }
        """.trimIndent()

        @Serializable
        data class Message(val role: String, val content: String)
        @Serializable
        data class Choice(val message: Message)
        @Serializable
        data class Response(val choices: List<Choice>)

        val response: Response = httpClient.post("https://api.openai.com/v1/chat/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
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
   ): String {
       val prompt = buildWordTranslationPrompt(word, fullContext, wordLang, targetLang)
       return chatCompletion(prompt)
   }

   override suspend fun explainWord(
       word: String,
       fullContext: String,
       wordLang: String,
       targetLang: String
   ): WordExplanation {
       val prompt = buildWordExplanationPrompt(word, fullContext, wordLang, targetLang)
       return parseWordExplanation(chatCompletion(prompt), json)
   }

   override suspend fun generateMorphologicalVariations(
       word: String,
       baseForm: String,
       fullContext: String,
       wordLang: String
   ): List<String> {
       val prompt = buildMorphologicalVariationsPrompt(word)
       return parseMorphologicalVariations(chatCompletion(prompt), json)
   }

   private suspend fun chatCompletion(prompt: String): String {
        @Serializable
        data class Message(val role: String, val content: String)
        @Serializable
        data class Request(val model: String, val messages: List<Message>)
        @Serializable
        data class Choice(val message: Message)
        @Serializable
        data class Response(val choices: List<Choice>)

        val response: Response = httpClient.post("https://api.openai.com/v1/chat/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(Request(model = model, messages = listOf(Message("user", prompt))))
        }.body()
        return response.choices.first().message.content
    }

    private fun parseQuestionResult(raw: String): QuestionResult {
        @Serializable
        data class QR(val question: String, val suggestedAnswer: String)
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .trimEnd()
            .removeSuffix("```")
            .trim()
        val qr = json.decodeFromString<QR>(cleaned)
        return QuestionResult(question = qr.question, suggestedAnswer = qr.suggestedAnswer)
    }

    private fun parseDailyWord(raw: String): Card {
        @Serializable
        data class DW(val front: String, val back: String)
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .trimEnd()
            .removeSuffix("```")
            .trim()
        val dw = json.decodeFromString<DW>(cleaned)
        return Card(id = -1L, deckId = -1L, front = dw.front, back = dw.back, createdAt = 0L)
    }
}
