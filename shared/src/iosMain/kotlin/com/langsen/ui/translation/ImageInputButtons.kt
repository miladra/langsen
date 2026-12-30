package com.langsen.ui.translation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.langsen.domain.model.SpeechToTextEngine

@Composable
actual fun ImageInputButtons(
    onCameraClick: () -> Unit,
    onGalleryImagePicked: (ByteArray) -> Unit,
    onVoiceRecordingReady: (ByteArray) -> Unit,
    speechToTextEngine: SpeechToTextEngine,
    speechLanguage: String,
    onTinyAsrProgress: (String) -> Unit,
    onTinyAsrFinished: (String) -> Unit,
    onTinyAsrError: (String) -> Unit,
    onPermissionDenied: (String) -> Unit,
    modifier: Modifier
) {
    // Not shown on iOS
}
