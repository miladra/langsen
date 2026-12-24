package com.langsen.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.langsen.db.LangsenDb
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.PracticeRecord
import com.langsen.domain.model.PracticeTtsAudio
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.repository.PracticeHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock

class PracticeHistoryRepositoryImpl(private val db: LangsenDb) : PracticeHistoryRepository {
    override fun observeByDeck(deckId: Long): Flow<List<PracticeRecord>> =
        db.practiceRecordQueries.selectByDeck(deckId)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                rows.map {
                    PracticeRecord(
                        id = it.id,
                        deckId = it.deckId,
                        question = it.question,
                        suggestedAnswer = it.suggestedAnswer,
                        hasQuestionAudio = it.hasQuestionAudio != 0L,
                        hasSuggestedAnswerAudio = it.hasSuggestedAnswerAudio != 0L,
                        createdAt = it.createdAt
                    )
                }
            }

    override suspend fun deleteRecord(recordId: Long) {
        db.practiceRecordQueries.deleteById(recordId)
    }

    override suspend fun createRecord(
        deckId: Long,
        question: String,
        suggestedAnswer: String
    ): Long {
        val now = Clock.System.now().toEpochMilliseconds()
        return db.practiceRecordQueries.transactionWithResult {
            db.practiceRecordQueries.insert(deckId, question, suggestedAnswer, now)
            db.practiceRecordQueries.lastInsertId().executeAsOne()
        }
    }

    override suspend fun saveTtsAudio(recordId: Long, kind: PracticeAudioKind, audio: PracticeTtsAudio) {
        when (kind) {
            PracticeAudioKind.QUESTION ->
                db.practiceRecordQueries.saveQuestionAudio(audio.bytes, audio.engine.name, recordId)
            PracticeAudioKind.SUGGESTED_ANSWER ->
                db.practiceRecordQueries.saveSuggestedAnswerAudio(audio.bytes, audio.engine.name, recordId)
        }
    }

    override suspend fun getTtsAudio(recordId: Long, kind: PracticeAudioKind): PracticeTtsAudio? =
        when (kind) {
            PracticeAudioKind.QUESTION ->
                db.practiceRecordQueries.selectQuestionAudioById(recordId).executeAsOneOrNull()
                    ?.let { row ->
                        row.questionAudio?.let { audio ->
                            PracticeTtsAudio(audio, SpeechEngine.valueOf(row.questionAudioEngine))
                        }
                    }
            PracticeAudioKind.SUGGESTED_ANSWER ->
                db.practiceRecordQueries.selectSuggestedAnswerAudioById(recordId).executeAsOneOrNull()
                    ?.let { row ->
                        row.suggestedAnswerAudio?.let { audio ->
                            PracticeTtsAudio(audio, SpeechEngine.valueOf(row.suggestedAnswerAudioEngine))
                        }
                    }
        }
}
