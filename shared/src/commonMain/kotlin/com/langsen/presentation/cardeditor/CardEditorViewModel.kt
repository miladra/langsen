package com.langsen.presentation.cardeditor

import com.langsen.domain.model.Card
import com.langsen.domain.usecase.CreateCardUseCase
import com.langsen.domain.usecase.UpdateCardUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CardEditorViewModel(
    private val createCard: CreateCardUseCase,
    private val updateCard: UpdateCardUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(CardEditorState())
    val state: StateFlow<CardEditorState> = _state.asStateFlow()

    fun loadExistingCard(card: Card) {
        _state.update { it.copy(existingCard = card, front = card.front, back = card.back, grammarPattern = card.grammarPattern) }
    }

    fun onFrontChanged(value: String) = _state.update { it.copy(front = value) }
    fun onBackChanged(value: String) = _state.update { it.copy(back = value) }
    fun onGrammarPatternChanged(value: String) = _state.update { it.copy(grammarPattern = value) }

    fun onSave(deckId: Long) {
        val s = _state.value
        val normalizedPattern = s.grammarPattern.trim()
        val hasPatternOnly = normalizedPattern.isNotBlank() && s.front.isBlank() && s.back.isBlank()
        if (!hasPatternOnly && (s.front.isBlank() || s.back.isBlank())) return
        _state.update { it.copy(isSaving = true, error = null) }
        scope.launch {
            runCatching {
                if (s.existingCard != null) {
                    updateCard(
                        s.existingCard.copy(
                            front = s.front.trim(),
                            back = s.back.trim(),
                            grammarPattern = normalizedPattern
                        )
                    )
                } else {
                    createCard(
                        deckId,
                        s.front.trim(),
                        s.back.trim(),
                        normalizedPattern
                    )
                }
            }.fold(
                onSuccess = { _state.update { it.copy(isSaving = false, savedSuccessfully = true) } },
                onFailure = { e -> _state.update { it.copy(isSaving = false, error = e.message ?: "Failed to save card") } }
            )
        }
    }
}
