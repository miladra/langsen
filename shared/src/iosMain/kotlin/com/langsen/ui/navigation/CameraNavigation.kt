package com.langsen.ui.navigation

import androidx.navigation.NavGraphBuilder

actual fun NavGraphBuilder.cameraRoute(onBack: () -> Unit) {
    // Not implemented on iOS
}
