package com.langsen.presentation.deckdetail

import com.langsen.domain.model.Card

sealed class DailyWordState {
    object Idle : DailyWordState()
    object Loading : DailyWordState()
    data class Ready(val card: Card) : DailyWordState()
    data class Error(val message: String) : DailyWordState()
}
