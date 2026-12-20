package com.langsen.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.langsen.ui.camera.CameraPreviewScreen

actual fun NavGraphBuilder.cameraRoute(onBack: () -> Unit) {
    composable(Screen.CameraPreview.route) {
        CameraPreviewScreen(onBack = onBack)
    }
}
