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

@Serializable private data class GeminiPart(val text: String? = null, val inlineData: GeminiInlineData? = null)
@Serializable private data class GeminiInlineData(val mimeType: String, val data: String)
@Serializable private data class GeminiContent(val parts: List<GeminiPart>)
@Serializable private data class GeminiRequest(val contents: List<GeminiContent>)
@Serializable private data class GeminiCandidate(val content: GeminiContent)
@Serializable private data class GeminiErrorDetail(val message: String)
@Serializable private data class GeminiResponse(val candidates: List<GeminiCandidate>? = null, val error: GeminiErrorDetail? = null)

class GeminiClient(
    private val httpClient: HttpClient,
    private val apiKey: String,
    private val model: String
) : AIClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun generateQuestion(card: Card, language: String, level: String): QuestionResult {
        val prompt = buildQuestionPrompt(card, language, level)
        val response = geminiCompletion(listOf(GeminiPart(text = prompt)))
        return parseQuestionResult(response)
    }

    override suspend fun generateGrammarQuestion(
        grammarPattern: String,
        language: String,
        level: String,
        sampleWord: String
    ): QuestionResult {
        val prompt = buildGrammarQuestionPrompt(grammarPattern, language, level, sampleWord)
        val response = geminiCompletion(listOf(GeminiPart(text = prompt)))
        return parseQuestionResult(response)
    }

    override suspend fun evaluateResponse(
        question: String, suggestedAnswer: String, userResponse: String,
        language: String, level: String
    ): String {
        val prompt = buildEvaluationPrompt(question, suggestedAnswer, userResponse, language, level)
        return geminiCompletion(listOf(GeminiPart(text = prompt)))
    }

    private suspend fun geminiCompletion(parts: List<GeminiPart>): String {
        val request = GeminiRequest(contents = listOf(GeminiContent(parts = parts)))
        val response: GeminiResponse = httpClient.post(
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        ) {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
        if (response.error != null) error("Gemini API error: ${response.error.message}")
        return response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            ?: error("Gemini returned no candidates")
    }

    override suspend fun generateDailyWord(language: String, level: String): Card {
        val prompt = buildDailyWordPrompt(language, level)
        val raw = geminiCompletion(listOf(GeminiPart(text = prompt)))
        return parseDailyWord(raw)
    }

    override suspend fun translateText(text: String, toLang: String): String {
        val prompt = buildTranslateTextPrompt(text, toLang)
        return geminiCompletion(listOf(GeminiPart(text = prompt)))
    }

    override suspend fun improveText(text: String, language: String): String =
        geminiCompletion(listOf(GeminiPart(text = buildImproveTextPrompt(text, language))))

    override suspend fun transcribeAudio(audioBytes: ByteArray, language: String): String {
        val base64 = audioBytes.encodeBase64()
        return geminiCompletion(listOf(
            GeminiPart(inlineData = GeminiInlineData(mimeType = "audio/mp4", data = base64)),
            GeminiPart(text = buildTranscriptionPrompt(language))
        ))
    }

    override suspend fun translateImage(imageBytes: ByteArray, toLang: String): String {
        val base64 = imageBytes.encodeBase64()
        return geminiCompletion(listOf(
            GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = base64)),
            GeminiPart(text = buildImageTranslationPrompt(toLang))
        ))
    }

   override suspend fun translateWord(
       word: String,
       fullContext: String,
       wordLang: String,
       targetLang: String
   ): String {
       val prompt = buildWordTranslationPrompt(word, fullContext, wordLang, targetLang)
       return geminiCompletion(listOf(GeminiPart(text = prompt)))
   }

   override suspend fun explainWord(
       word: String,
       fullContext: String,
       wordLang: String,
       targetLang: String
   ): WordExplanation {
       val prompt = buildWordExplanationPrompt(word, fullContext, wordLang, targetLang)
       return parseWordExplanation(geminiCompletion(listOf(GeminiPart(text = prompt))), json)
   }

   override suspend fun generateMorphologicalVariations(
       word: String,
       baseForm: String,
       fullContext: String,
       wordLang: String
   ): List<String> {
       val prompt = buildMorphologicalVariationsPrompt(word)
       return parseMorphologicalVariations(geminiCompletion(listOf(GeminiPart(text = prompt))), json)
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
