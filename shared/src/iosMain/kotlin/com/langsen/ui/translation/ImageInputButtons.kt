package com.langsen.ui.translation

import androidx.compose.runtime.Composable

@Composable
actual fun ImageInputButtons(
    onCameraClick: () -> Unit,
    onGalleryImagePicked: (ByteArray) -> Unit,
    onVoiceRecordingReady: (ByteArray) -> Unit,
    onPermissionDenied: (String) -> Unit
) {
    // Not shown on iOS
}
