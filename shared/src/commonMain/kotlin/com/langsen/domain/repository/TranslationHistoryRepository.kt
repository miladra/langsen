package com.langsen.domain.repository

data class TranslationHistoryItem(
    val sourceText: String,
    val translatedText: String
)

interface TranslationHistoryRepository {
    suspend fun getHistory(): List<TranslationHistoryItem>
    suspend fun addTranslation(sourceText: String, translatedText: String)
    suspend fun removeTranslation(item: TranslationHistoryItem)
    suspend fun clear()
}
