package com.langsen.presentation.decklist

import com.langsen.domain.usecase.CreateDeckUseCase
import com.langsen.domain.usecase.DeleteDeckUseCase
import com.langsen.domain.usecase.ExportDecksUseCase
import com.langsen.domain.usecase.GetDecksUseCase
import com.langsen.domain.usecase.ImportDecksUseCase
import com.langsen.domain.usecase.UpdateDeckUseCase
import com.langsen.domain.model.Deck
import com.langsen.platform.FilePicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeckListViewModel(
    private val getDecks: GetDecksUseCase,
    private val createDeck: CreateDeckUseCase,
    private val deleteDeck: DeleteDeckUseCase,
    private val exportDecks: ExportDecksUseCase,
    private val importDecks: ImportDecksUseCase,
    private val updateDeck: UpdateDeckUseCase,
    private val filePicker: FilePicker
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(DeckListState())
    val state: StateFlow<DeckListState> = _state.asStateFlow()

    init {
        scope.launch {
            getDecks().collect { decks ->
                _state.update { it.copy(decks = decks, isLoading = false) }
            }
        }
    }

    fun onShowCreateDialog() = _state.update { it.copy(showCreateDialog = true) }
    fun onDismissCreateDialog() = _state.update { it.copy(showCreateDialog = false, newDeckName = "", newDeckLanguage = "", newDeckLevel = "A1") }
    fun onNewDeckNameChanged(name: String) = _state.update { it.copy(newDeckName = name) }
    fun onNewDeckLanguageChanged(lang: String) = _state.update { it.copy(newDeckLanguage = lang) }
    fun onNewDeckLevelChanged(level: String) = _state.update { it.copy(newDeckLevel = level) }

    fun onShowEditDialog(deck: Deck) = _state.update {
        it.copy(
            deckToEdit = deck,
            editDeckName = deck.name,
            editDeckLanguage = deck.targetLanguage,
            editDeckLevel = deck.cefrLevel
        )
    }
    fun onDismissEditDialog() = _state.update {
        it.copy(deckToEdit = null, editDeckName = "", editDeckLanguage = "", editDeckLevel = "A1")
    }
    fun onEditDeckNameChanged(name: String) = _state.update { it.copy(editDeckName = name) }
    fun onEditDeckLanguageChanged(language: String) = _state.update { it.copy(editDeckLanguage = language) }
    fun onEditDeckLevelChanged(level: String) = _state.update { it.copy(editDeckLevel = level) }
    fun onUpdateDeck() {
        val s = _state.value
        val deck = s.deckToEdit ?: return
        if (s.editDeckName.isBlank() || s.editDeckLanguage.isBlank() || s.editDeckLevel.isBlank()) return
        scope.launch {
            updateDeck(
                deck.copy(
                    name = s.editDeckName.trim(),
                    targetLanguage = s.editDeckLanguage.trim(),
                    cefrLevel = s.editDeckLevel.trim()
                )
            )
            onDismissEditDialog()
        }
    }

    fun onCreateDeck() {
        val s = _state.value
        if (s.newDeckName.isBlank() || s.newDeckLanguage.isBlank() || s.newDeckLevel.isBlank()) return
        scope.launch {
            createDeck(s.newDeckName.trim(), s.newDeckLanguage.trim(), s.newDeckLevel.trim())
            _state.update { it.copy(showCreateDialog = false, newDeckName = "", newDeckLanguage = "", newDeckLevel = "A1") }
        }
    }

    fun onDeleteDeck(deckId: Long) {
        scope.launch { deleteDeck(deckId) }
    }

    fun onExport() {
        if (_state.value.isImportExportBusy) return
        scope.launch {
            _state.update { it.copy(isImportExportBusy = true, importExportError = null, importExportSuccess = null) }
            runCatching {
                val json = exportDecks()
                filePicker.pickFileToWrite(json, "langsen_backup.json")
            }.fold(
                onSuccess = { _state.update { it.copy(isImportExportBusy = false, importExportSuccess = "Export successful") } },
                onFailure = { e -> _state.update { it.copy(isImportExportBusy = false, importExportError = e.message ?: "Export failed") } }
            )
        }
    }

    fun onImport() {
        if (_state.value.isImportExportBusy) return
        scope.launch {
            _state.update { it.copy(isImportExportBusy = true, importExportError = null, importExportSuccess = null) }
            runCatching {
                val content = filePicker.pickFileToRead()
                if (content != null) importDecks(content)
                content != null
            }.fold(
                onSuccess = { imported ->
                    _state.update { it.copy(isImportExportBusy = false, importExportSuccess = if (imported) "Import successful" else null) }
                },
                onFailure = { e ->
                    _state.update { it.copy(isImportExportBusy = false, importExportError = e.message ?: "Import failed") }
                }
            )
        }
    }

    fun onImportExportMessageShown() = _state.update { it.copy(importExportError = null, importExportSuccess = null) }
}
