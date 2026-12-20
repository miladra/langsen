package com.langsen.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.langsen.android.ui.theme.LangsenTheme
import com.langsen.platform.FilePicker
import com.langsen.platform.TextToSpeech
import com.langsen.platform.androidAppContext
import com.langsen.ui.navigation.AppNavigation
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        androidAppContext = applicationContext
        GlobalContext.get().declare(FilePicker { current!! }, allowOverride = true)
        GlobalContext.get().declare(TextToSpeech(), allowOverride = true)
        setContent {
            LangsenTheme {
                AppNavigation()
            }
        }
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    companion object {
        var current: MainActivity? = null
    }
}
