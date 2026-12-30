package com.langsen.data.ai

import com.langsen.domain.model.Card
import com.langsen.domain.model.QuestionResult
import com.langsen.domain.model.WordExplanation

interface AIClient {
    suspend fun generateQuestion(card: Card, language: String, level: String): QuestionResult
    suspend fun generateGrammarQuestion(
        grammarPattern: String,
        language: String,
        level: String,
        sampleWord: String = ""
    ): QuestionResult
    suspend fun evaluateResponse(
        question: String,
        suggestedAnswer: String,
        userResponse: String,
        language: String,
        level: String
    ): String
    suspend fun generateDailyWord(language: String, level: String): Card
    suspend fun translateText(text: String, toLang: String): String
    suspend fun improveText(text: String, language: String): String
    suspend fun translateWord(
        word: String,
        fullContext: String,
        wordLang: String,
        targetLang: String
    ): String
    suspend fun explainWord(
        word: String,
        fullContext: String,
        wordLang: String,
        targetLang: String
    ): WordExplanation
    suspend fun generateMorphologicalVariations(
        word: String,
        baseForm: String,
        fullContext: String,
        wordLang: String
    ): List<String>
    suspend fun translateImage(imageBytes: ByteArray, toLang: String): String
    suspend fun transcribeAudio(audioBytes: ByteArray, language: String = ""): String
}
