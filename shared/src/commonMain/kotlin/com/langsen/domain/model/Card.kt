package com.langsen.domain.model

data class Card(
    val id: Long,
    val deckId: Long,
    val front: String,
    val back: String,
    val grammarPattern: String = "",
    val createdAt: Long,
    val intervalDays: Double = 1.0,
    val easeFactor: Double = 2.5,
    val dueAt: Long = 0L,
    val reviewCount: Int = 0
)
