package com.langsen.ui.translation

import androidx.compose.runtime.Composable
import com.langsen.domain.model.SpeechToTextEngine

@Composable
expect fun SpeakAnswerButton(
    speechToTextEngine: SpeechToTextEngine,
    speechLanguage: String,
    onRecordingReady: (ByteArray) -> Unit,
    onTinyAsrProgress: (String) -> Unit,
    onTinyAsrFinished: (String) -> Unit,
    onTinyAsrError: (String) -> Unit,
    onPermissionDenied: (String) -> Unit
)
