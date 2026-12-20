package com.langsen.data.ai

import com.langsen.domain.model.WordExplanation
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal fun parseWordExplanation(raw: String, json: Json = Json { ignoreUnknownKeys = true }): WordExplanation {
    val cleaned = sanitizeJson(raw)

    return try {
        json.decodeFromString<WordExplanation>(cleaned)
    } catch (_: SerializationException) {
        WordExplanation(
            word = extractStringField(cleaned, "word") ?: "",
            meaning = extractStringField(cleaned, "meaning") ?: "",
            partOfSpeech = extractStringField(cleaned, "partOfSpeech") ?: "",
            grammarExplanation = extractStringField(cleaned, "grammarExplanation") ?: "",
            origin = extractStringField(cleaned, "origin") ?: "",
            etymology = extractStringField(cleaned, "etymology") ?: "Inflectional forms unavailable."
        )
    }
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
