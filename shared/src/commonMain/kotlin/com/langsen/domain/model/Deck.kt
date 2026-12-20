package com.langsen.domain.model

data class Deck(
    val id: Long,
    val name: String,
    val targetLanguage: String,
    val cefrLevel: String,
    val createdAt: Long
)
