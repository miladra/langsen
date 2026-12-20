package com.langsen.ui.translation

import androidx.compose.runtime.Composable

@Composable
actual fun SpeakAnswerButton(
    onRecordingReady: (ByteArray) -> Unit,
    onPermissionDenied: (String) -> Unit
) {
    // iOS AudioRecorder is not yet implemented
}
