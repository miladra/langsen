package com.langsen.platform

import com.langsen.domain.usecase.TranscribeAudioUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SpeechRecognizer(private val transcribeAudio: TranscribeAudioUseCase) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val recorder = AudioRecorder()
    private var pendingResult: ((String) -> Unit)? = null
    private var pendingError: ((String) -> Unit)? = null

    fun isAvailable(): Boolean = true

    fun startListening(onResult: (String) -> Unit, onError: (String) -> Unit) {
        pendingResult = onResult
        pendingError = onError
        runCatching { recorder.start() }.onFailure { e ->
            pendingResult = null
            pendingError = null
            onError(e.message ?: "Could not start recording")
        }
    }

    fun stopListening() {
        val onResult = pendingResult ?: return
        val onError = pendingError ?: return
        pendingResult = null
        pendingError = null
        scope.launch {
            val bytes = runCatching {
                withContext(Dispatchers.Default) { recorder.stop() }
            }.getOrElse { e ->
                onError(e.message ?: "Could not stop recording")
                return@launch
            }
            if (bytes.isEmpty()) {
                onError("Recording was empty, please try again")
                return@launch
            }
            runCatching { transcribeAudio(bytes) }.fold(
                onSuccess = { onResult(it) },
                onFailure = { e -> onError(e.message ?: "Transcription failed") }
            )
        }
    }
}
