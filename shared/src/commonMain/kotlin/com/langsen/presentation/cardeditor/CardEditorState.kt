package com.langsen.presentation.cardeditor

import com.langsen.domain.model.Card

data class CardEditorState(
    val front: String = "",
    val back: String = "",
    val grammarPattern: String = "",
    val isSaving: Boolean = false,
    val savedSuccessfully: Boolean = false,
    val existingCard: Card? = null,
    val error: String? = null
)
