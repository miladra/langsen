package com.langsen.domain.model

object CefrLevel {
    val levels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

    fun normalize(level: String): String {
        val normalized = level.trim().uppercase()
        return when {
            normalized.matches(Regex("""[ABC][12](\.[1-9])?""")) -> normalized
            else -> "A1"
        }
    }
}
