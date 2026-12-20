package com.langsen.presentation.deckdetail

import com.langsen.domain.model.Card
import com.langsen.domain.model.Deck
import com.langsen.domain.repository.DeckRepository
import com.langsen.domain.usecase.CreateCardUseCase
import com.langsen.domain.usecase.DeleteCardUseCase
import com.langsen.domain.usecase.GenerateDailyWordUseCase
import com.langsen.domain.usecase.GetCardsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeckDetailViewModel(
    private val getCards: GetCardsUseCase,
    private val deleteCard: DeleteCardUseCase,
    private val generateDailyWord: GenerateDailyWordUseCase,
    private val createCard: CreateCardUseCase,
    private val deckRepository: DeckRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(DeckDetailState())
    val state: StateFlow<DeckDetailState> = _state.asStateFlow()

    private val _dailyWordState = MutableStateFlow<DailyWordState>(DailyWordState.Idle)
    val dailyWordState: StateFlow<DailyWordState> = _dailyWordState.asStateFlow()

    fun loadDeck(deckId: Long) {
        _state.update { it.copy(isLoading = true) }
        scope.launch {
            val deck = deckRepository.getDeck(deckId)
            _state.update { it.copy(deck = deck) }
            getCards(deckId).collect { cards ->
                _state.update { it.copy(cards = cards, isLoading = false) }
            }
        }
    }

    fun loadDeck(deck: Deck) {
        _state.update { it.copy(deck = deck) }
        scope.launch {
            getCards(deck.id).collect { cards ->
                _state.update { it.copy(cards = cards, isLoading = false) }
            }
        }
    }

    fun onDeleteCard(cardId: Long) {
        scope.launch { deleteCard(cardId) }
    }

    fun onGetWord(deck: Deck) {
        _dailyWordState.value = DailyWordState.Loading
        scope.launch {
            generateDailyWord(deck)
                .onSuccess { card -> _dailyWordState.value = DailyWordState.Ready(card) }
                .onFailure { e -> _dailyWordState.value = DailyWordState.Error(e.message ?: "Failed to generate word") }
        }
    }

    fun onGetAnother(deck: Deck) = onGetWord(deck)

    fun onSaveWord(card: Card) {
        _dailyWordState.value = DailyWordState.Idle  // synchronous, blocks second tap immediately
        scope.launch {
            runCatching { createCard(card.deckId, card.front, card.back) }
        }
    }
}
