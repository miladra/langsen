package com.langsen.data.settings

import com.langsen.domain.repository.TranslationHistoryItem
import com.langsen.domain.repository.TranslationHistoryRepository
import com.langsen.platform.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val KEY_TRANSLATION_HISTORY = "translation_history_v1"

@Serializable
private data class TranslationHistoryItemDto(
    val sourceText: String,
    val translatedText: String
)

@Serializable
private data class TranslationHistoryDto(
    val items: List<TranslationHistoryItemDto> = emptyList()
)

class TranslationHistoryRepositoryImpl(
    private val store: KeyValueStore
) : TranslationHistoryRepository {
    override suspend fun getHistory(): List<TranslationHistoryItem> {
        val json = store.getString(KEY_TRANSLATION_HISTORY) ?: return emptyList()
        return runCatching { Json.decodeFromString<TranslationHistoryDto>(json) }
            .getOrNull()
            ?.items
            ?.filter { it.sourceText.isNotBlank() && it.translatedText.isNotBlank() }
            ?.map { TranslationHistoryItem(it.sourceText.trim(), it.translatedText.trim()) }
            ?: emptyList()
    }

    override suspend fun addTranslation(sourceText: String, translatedText: String) {
        val source = sourceText.trim()
        val translated = translatedText.trim()
        if (source.isBlank() || translated.isBlank()) return

        val items = getHistory().toMutableList()
        items.removeAll { it.sourceText == source && it.translatedText == translated }
        items.add(0, TranslationHistoryItem(source, translated))

        val limited = items.distinctBy { it.sourceText to it.translatedText }.take(20)
        store.putString(KEY_TRANSLATION_HISTORY, Json.encodeToString(TranslationHistoryDto(limited.map { TranslationHistoryItemDto(it.sourceText, it.translatedText) })))
    }

    override suspend fun removeTranslation(item: TranslationHistoryItem) {
        val items = getHistory().toMutableList()
        items.remove(item)
        store.putString(KEY_TRANSLATION_HISTORY, Json.encodeToString(TranslationHistoryDto(items.map { TranslationHistoryItemDto(it.sourceText, it.translatedText) })))
    }

    override suspend fun clear() {
        store.remove(KEY_TRANSLATION_HISTORY)
    }
}
