package com.langsen.ui.translation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.platform.AudioRecorder
import com.langsen.platform.TinyAsrStreamingRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRecording by remember { mutableStateOf(false) }
    var isStopping by remember { mutableStateOf(false) }
    var isTinyAsrStarting by remember { mutableStateOf(false) }
    var recordingWithTinyAsr by remember { mutableStateOf(false) }
    val recorder = remember { AudioRecorder() }
    val tinyAsr = remember { TinyAsrStreamingRecognizer() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) onPermissionDenied("Microphone permission is required to record voice")
    }

    DisposableEffect(Unit) {
        onDispose {
            if (recorder.isRecording()) runCatching { recorder.stop() }
            tinyAsr.close()
        }
    }

    OutlinedButton(
        onClick = {
            if (isStopping || isTinyAsrStarting) return@OutlinedButton
            if (!isRecording) {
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
                    onTinyAsrProgress("")
                    tinyAsr.start(
                        language = speechLanguage,
                        onListeningChanged = { listening ->
                            isTinyAsrStarting = false
                            isRecording = listening
                        },
                        onTextChanged = onTinyAsrProgress,
                        onFinished = { transcript ->
                            isTinyAsrStarting = false
                            isStopping = false
                            isRecording = false
                            recordingWithTinyAsr = false
                            onTinyAsrFinished(transcript)
                        },
                        onError = { message ->
                            isTinyAsrStarting = false
                            isStopping = false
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
                isRecording = false
                isStopping = true
                if (recordingWithTinyAsr) {
                    tinyAsr.stop()
                } else {
                    scope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            runCatching { recorder.stop() }.getOrDefault(ByteArray(0))
                        }
                        isStopping = false
                        if (bytes.isNotEmpty()) onRecordingReady(bytes)
                        else onPermissionDenied("Recording was empty, please try again")
                    }
                }
            }
        },
        enabled = !isStopping && !isTinyAsrStarting,
        colors = if (isRecording)
            ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else
            ButtonDefaults.outlinedButtonColors()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isStopping || isTinyAsrStarting) {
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
                Text("Stop")
            } else {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Speak answer")
            }
        }
    }
}
