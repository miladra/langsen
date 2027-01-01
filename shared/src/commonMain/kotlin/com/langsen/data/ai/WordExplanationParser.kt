package com.langsen.data.ai

import com.langsen.domain.model.WordExplanation
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

internal fun parseWordExplanation(raw: String, json: Json = Json { ignoreUnknownKeys = true }): WordExplanation {
    val cleaned = sanitizeJson(raw)

    return try {
        json.decodeFromString<WordExplanation>(cleaned)
    } catch (_: SerializationException) {
        WordExplanation(
            word = extractStringField(cleaned, "word") ?: "",
            meaning = extractStringField(cleaned, "meaning") ?: "",
            grammarExplanation = extractStringField(cleaned, "grammarExplanation") ?: "",
            origin = extractStringField(cleaned, "origin") ?: "",
            mentalShortcuts = extractStringField(cleaned, "mentalShortcuts") ?: "",
            memoryTricks = extractStringField(cleaned, "memoryTricks") ?: "",
            commonPitfalls = extractStringField(cleaned, "commonPitfalls") ?: "",
            morphologicalVariations = extractMorphologicalVariations(cleaned, json)
        )
    }
}

internal fun parseMorphologicalVariations(
    raw: String,
    json: Json = Json { ignoreUnknownKeys = true }
): List<String> {
    val cleaned = sanitizeJsonArray(raw)
    return try {
        json.decodeFromString<List<String>>(cleaned)
            .map(String::trim)
            .filter(String::isNotEmpty)
    } catch (_: SerializationException) {
        listOf(raw)
    }
}

private fun extractMorphologicalVariations(raw: String, json: Json): List<String> {
    val root = try {
        json.parseToJsonElement(raw) as? JsonObject ?: return emptyList()
    } catch (_: SerializationException) {
        return emptyList()
    }

    val variations = root["morphologicalVariations"] ?: return emptyList()
    return try {
        json.decodeFromJsonElement<List<String>>(variations)
    } catch (_: SerializationException) {
        emptyList()
    }
}

private fun sanitizeJsonArray(raw: String): String {
    val trimmed = raw.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .trimEnd()
        .removeSuffix("```")
        .trim()

    val start = trimmed.indexOf('[')
    val end = trimmed.lastIndexOf(']')
    if (start == -1 || end <= start) return trimmed
    return trimmed.substring(start, end + 1).replace(",]", "]")
}

private fun sanitizeJson(raw: String): String {
    val trimmed = raw.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .trimEnd()
        .removeSuffix("```")
        .trim()

    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    if (start == -1 || end <= start) return trimmed

    return trimmed.substring(start, end + 1)
        .replace(",}", "}")
        .replace(",]", "]")
}

private fun extractStringField(json: String, fieldName: String): String? {
    val escapedName = Regex.escape(fieldName)
    val pattern = """\"$escapedName\"\s*:\s*\"((?:\\.|[^"\\])*)\""""
    val match = Regex(pattern).find(json)
    return match?.groupValues?.get(1)
        ?.replace("\\n", "\n")
        ?.replace("\\\"", "\"")
}
