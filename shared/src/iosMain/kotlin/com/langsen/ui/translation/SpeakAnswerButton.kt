package com.langsen.ui.translation

import androidx.compose.runtime.Composable
import com.langsen.domain.model.SpeechToTextEngine

@Composable
actual fun SpeakAnswerButton(
    speechToTextEngine: SpeechToTextEngine,
    speechLanguage: String,
    onRecordingReady: (ByteArray) -> Unit,
    onTinyAsrProgress: (String) -> Unit,
    onTinyAsrFinished: (String) -> Unit,
    onTinyAsrError: (String) -> Unit,
    onPermissionDenied: (String) -> Unit
) {
    // iOS AudioRecorder is not yet implemented
}
