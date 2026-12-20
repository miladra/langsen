package com.langsen.di

import com.langsen.platform.DatabaseDriverFactory
import com.langsen.platform.FilePicker
import com.langsen.platform.KeyValueStore
import com.langsen.platform.TextToSpeech
import org.koin.core.context.startKoin
import org.koin.dsl.module

fun doInitKoin() = startKoin {
    modules(
        sharedModule,
        module {
            single { DatabaseDriverFactory() }
            single { KeyValueStore() }
            single { FilePicker() }
            single { TextToSpeech() }
        }
    )
}
