package com.langsen.android

import android.app.Application
import android.content.Context
import com.langsen.di.sharedModule
import com.langsen.platform.DatabaseDriverFactory
import com.langsen.platform.KeyValueStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class LangsenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = this
        startKoin {
            androidContext(this@LangsenApp)
            modules(
                sharedModule,
                module {
                    single { DatabaseDriverFactory(androidContext()) }
                    single { KeyValueStore(androidContext()) }
                }
            )
        }
    }

    companion object {
        lateinit var appContext: Context
    }
}
