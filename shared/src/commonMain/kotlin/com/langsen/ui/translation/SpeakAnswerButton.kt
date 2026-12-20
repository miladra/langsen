package com.langsen.ui.translation

import androidx.compose.runtime.Composable

@Composable
expect fun SpeakAnswerButton(
    onRecordingReady: (ByteArray) -> Unit,
    onPermissionDenied: (String) -> Unit
)
