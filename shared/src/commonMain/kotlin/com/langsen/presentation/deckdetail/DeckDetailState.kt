package com.langsen.presentation.deckdetail

import com.langsen.domain.model.Card
import com.langsen.domain.model.Deck

data class DeckDetailState(
    val deck: Deck? = null,
    val cards: List<Card> = emptyList(),
    val isLoading: Boolean = true
)
