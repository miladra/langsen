package com.langsen.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.langsen.android.ui.theme.LangsenTheme
import com.langsen.platform.FilePicker
import com.langsen.platform.TextToSpeech
import com.langsen.platform.androidAppContext
import com.langsen.ui.navigation.AppNavigation
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val isDarkTheme = (
            resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
            ) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = if (isDarkTheme) {
            android.graphics.Color.parseColor("#111827")
        } else {
            android.graphics.Color.WHITE
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
        }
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
