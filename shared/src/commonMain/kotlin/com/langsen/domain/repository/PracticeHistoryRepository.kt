package com.langsen.domain.repository

import com.langsen.domain.model.PracticeRecord
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.PracticeTtsAudio
import kotlinx.coroutines.flow.Flow

interface PracticeHistoryRepository {
    fun observeByDeck(deckId: Long): Flow<List<PracticeRecord>>
    suspend fun deleteRecord(recordId: Long)
    suspend fun createRecord(deckId: Long, question: String, suggestedAnswer: String): Long
    suspend fun saveTtsAudio(recordId: Long, kind: PracticeAudioKind, audio: PracticeTtsAudio)
    suspend fun getTtsAudio(recordId: Long, kind: PracticeAudioKind): PracticeTtsAudio?
}
