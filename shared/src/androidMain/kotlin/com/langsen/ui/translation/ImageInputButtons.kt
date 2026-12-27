package com.langsen.ui.translation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.langsen.platform.AudioRecorder
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.platform.TinyAsrStreamingRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onPermissionDenied: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onCameraClick()
        else onPermissionDenied("Camera permission is required to scan text")
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) onPermissionDenied("Microphone permission is required to record voice")
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) onGalleryImagePicked(bytes)
            else onPermissionDenied("Could not read image")
        }
    }

    var isRecording by remember { mutableStateOf(false) }
    var isTinyAsrStarting by remember { mutableStateOf(false) }
    var recordingWithTinyAsr by remember { mutableStateOf(false) }
    val recorder = remember { AudioRecorder() }
    val tinyAsr = remember { TinyAsrStreamingRecognizer() }

    DisposableEffect(Unit) {
        onDispose {
            if (recorder.isRecording()) runCatching { recorder.stop() }
            tinyAsr.close()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) onCameraClick()
                else permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = "Scan text")
        }

        OutlinedButton(
            onClick = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Image, contentDescription = "Gallery")
        }

        OutlinedButton(
            onClick = {
                if (!isRecording && !isTinyAsrStarting) {
                    val micGranted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!micGranted) {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@OutlinedButton
                    }
                    if (speechToTextEngine == SpeechToTextEngine.TINYASR) {
                        isTinyAsrStarting = true
                        recordingWithTinyAsr = true
                        tinyAsr.start(
                            language = speechLanguage,
                            onListeningChanged = { listening ->
                                isTinyAsrStarting = false
                                isRecording = listening
                            },
                            onTextChanged = onTinyAsrProgress,
                            onFinished = { transcript ->
                                isTinyAsrStarting = false
                                recordingWithTinyAsr = false
                                onTinyAsrProgress("")
                                onTinyAsrFinished(transcript)
                            },
                            onError = { message ->
                                isTinyAsrStarting = false
                                isRecording = false
                                recordingWithTinyAsr = false
                                onTinyAsrProgress("")
                                onTinyAsrError(message)
                            }
                        )
                        return@OutlinedButton
                    }
                    runCatching { recorder.start() }.onFailure { e ->
                        onPermissionDenied(e.message ?: "Could not start recording")
                        return@OutlinedButton
                    }
                    isRecording = true
                } else {
                    if (recordingWithTinyAsr) {
                        isRecording = false
                        isTinyAsrStarting = true
                        tinyAsr.stop()
                    } else {
                        isRecording = false
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) {
                                runCatching { recorder.stop() }.getOrDefault(ByteArray(0))
                            }
                            if (bytes.isNotEmpty()) onVoiceRecordingReady(bytes)
                            else onPermissionDenied("Recording was empty, please try again")
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f),
            enabled = !isTinyAsrStarting,
            colors = if (isRecording)
                ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            else
                ButtonDefaults.outlinedButtonColors()
        ) {
            if (isTinyAsrStarting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            } else if (isRecording) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Icon(Icons.Default.Mic, contentDescription = "Voice")
            }
        }
    }
}
