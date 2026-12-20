package com.langsen

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.window.ComposeUIViewController
import com.langsen.ui.navigation.AppNavigation

fun MainViewController() = ComposeUIViewController {
    MaterialTheme {
        AppNavigation()
    }
}
