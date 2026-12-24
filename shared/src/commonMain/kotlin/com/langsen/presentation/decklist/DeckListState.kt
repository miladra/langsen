package com.langsen.presentation.decklist

import com.langsen.domain.model.Deck

data class DeckListState(
    val decks: List<Deck> = emptyList(),
    val isLoading: Boolean = false,
    val showCreateDialog: Boolean = false,
    val newDeckName: String = "",
    val newDeckLanguage: String = "",
    val newDeckLevel: String = "A1",
    val deckToEdit: Deck? = null,
    val editDeckName: String = "",
    val editDeckLanguage: String = "",
    val editDeckLevel: String = "A1",
    val isImportExportBusy: Boolean = false,
    val importExportError: String? = null,
    val importExportSuccess: String? = null
)
