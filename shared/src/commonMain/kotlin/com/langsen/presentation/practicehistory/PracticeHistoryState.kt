package com.langsen.presentation.practicehistory

import com.langsen.domain.model.PracticeRecord
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.WordExplanation

data class PracticeHistoryState(
    val isLoading: Boolean = true,
    val records: List<PracticeRecord> = emptyList(),
    val playingRecordId: Long? = null,
    val playingAudioKind: PracticeAudioKind? = null,
    val wordExplanationRecordId: Long? = null,
    val selectedWord: String? = null,
    val wordExplanation: WordExplanation? = null,
    val isExplainingWord: Boolean = false,
    val wordExplanationError: String? = null,
    val isLoadingMorphologicalVariations: Boolean = false,
    val hasRequestedMorphologicalVariations: Boolean = false,
    val morphologicalVariationsError: String? = null,
    val error: String? = null
)
