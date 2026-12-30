package com.langsen.di

import com.langsen.data.ai.AIClientFactory
import com.langsen.data.ai.EvaluateResponseUseCase
import com.langsen.data.ai.GenerateGrammarQuestionUseCase
import com.langsen.data.ai.GenerateQuestionUseCase
import com.langsen.data.ai.GeminiTtsClient
import com.langsen.data.ai.TextToSpeechService
import com.langsen.data.ai.createHttpClient
import com.langsen.data.db.CardRepositoryImpl
import com.langsen.data.db.DeckRepositoryImpl
import com.langsen.data.db.PracticeHistoryRepositoryImpl
import com.langsen.data.db.createDatabase
import com.langsen.data.settings.AISettingsRepositoryImpl
import com.langsen.data.settings.TranslationHistoryRepositoryImpl
import com.langsen.domain.repository.AISettingsRepository
import com.langsen.domain.repository.CardRepository
import com.langsen.domain.repository.DeckRepository
import com.langsen.domain.repository.PracticeHistoryRepository
import com.langsen.domain.repository.TranslationHistoryRepository
import com.langsen.domain.usecase.*
import com.langsen.domain.usecase.GenerateDailyWordUseCase
import com.langsen.domain.usecase.GetNextCardUseCase
import com.langsen.domain.usecase.RecordReviewUseCase
import com.langsen.domain.usecase.TranslateTextUseCase
import com.langsen.domain.usecase.TranslateWordUseCase
import com.langsen.platform.CameraController
import com.langsen.platform.DatabaseDriverFactory
import com.langsen.platform.FilePicker
import com.langsen.platform.TextRecognizer
import com.langsen.presentation.camera.CameraViewModel
import com.langsen.presentation.cardeditor.CardEditorViewModel
import com.langsen.presentation.deckdetail.DeckDetailViewModel
import com.langsen.presentation.decklist.DeckListViewModel
import com.langsen.presentation.practice.PracticeViewModel
import com.langsen.presentation.practicehistory.PracticeHistoryViewModel
import com.langsen.presentation.settings.SettingsViewModel
import com.langsen.presentation.translation.TranslationViewModel
import org.koin.dsl.module

val sharedModule = module {
    // Database
    single { createDatabase(get<DatabaseDriverFactory>().createDriver()) }

    // Repositories
    single<DeckRepository> { DeckRepositoryImpl(get()) }
    single<PracticeHistoryRepository> { PracticeHistoryRepositoryImpl(get()) }
    single<CardRepository> { CardRepositoryImpl(get()) }
    single<AISettingsRepository> { AISettingsRepositoryImpl(get()) }
    single<TranslationHistoryRepository> { TranslationHistoryRepositoryImpl(get()) }

    // AI
    single { createHttpClient() }
    single { AIClientFactory(get()) }
    single { GeminiTtsClient(get()) }
    single { TextToSpeechService(get(), get(), get()) }
    factory { GenerateQuestionUseCase(get(), get()) }
    factory { GenerateGrammarQuestionUseCase(get(), get()) }
    factory { EvaluateResponseUseCase(get(), get()) }
    factory { GenerateDailyWordUseCase(get(), get()) }

    // Translation use cases
    factory { ImproveTextUseCase(get(), get()) }
    factory { TranslateTextUseCase(get(), get()) }
    factory { TranslateWordUseCase(get(), get()) }
    factory { ExplainWordUseCase(get(), get()) }
    factory { ExplainWordMorphologicalVariationsUseCase(get(), get()) }
    factory { TranslateImageUseCase(get(), get()) }
    factory { TranslateVoiceUseCase(get(), get()) }
    factory { TranscribeAudioUseCase(get(), get()) }

    // Translation ViewModel
    single { TranslationViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }

    // Use cases
    factory { GetDecksUseCase(get()) }
    factory { CreateDeckUseCase(get()) }
    factory { UpdateDeckUseCase(get()) }
    factory { DeleteDeckUseCase(get()) }
    factory { GetCardsUseCase(get()) }
    factory { CreateCardUseCase(get()) }
    factory { UpdateCardUseCase(get()) }
    factory { DeleteCardUseCase(get()) }
    factory { GetRandomCardUseCase(get()) }
    factory { GetNextCardUseCase(get()) }
    factory { RecordReviewUseCase(get()) }
    factory { GetAISettingsUseCase(get()) }
    factory { SaveAISettingsUseCase(get()) }
    factory { ExportDecksUseCase(get(), get()) }
    factory { ImportDecksUseCase(get(), get()) }

    // ViewModels
    single { DeckListViewModel(get(), get(), get(), get(), get(), get(), get<FilePicker>()) }
    factory { DeckDetailViewModel(get(), get(), get(), get(), get<DeckRepository>()) }
    factory { CardEditorViewModel(get(), get()) }
    factory {
        PracticeViewModel(
            get<GetNextCardUseCase>(),
            get(),
            get(),
            get(),
            get<RecordReviewUseCase>(),
            get<TranscribeAudioUseCase>(),
            get<ExplainWordUseCase>(),
            get<ExplainWordMorphologicalVariationsUseCase>(),
            get<DeckRepository>(),
            get<PracticeHistoryRepository>(),
            get<GetAISettingsUseCase>()
        )
    }
    factory { PracticeHistoryViewModel(get(), get(), get(), get()) }
    factory { SettingsViewModel(get(), get()) }

    // Camera OCR
    factory { CameraController() }
    factory { TextRecognizer() }
    single { CameraViewModel(get(), get()) }
}
