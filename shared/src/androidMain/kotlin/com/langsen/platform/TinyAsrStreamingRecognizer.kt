package com.langsen.platform

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.langsen.platform.TinyAsrModelFiles.ModelFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.concurrent.atomic.AtomicBoolean

internal class TinyAsrStreamingRecognizer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stopRequested = AtomicBoolean(false)
    @Volatile private var audioRecord: AudioRecord? = null
    private var worker: Job? = null
    private var modelHandle = 0L
    private var loadedModelPack: String? = null

    fun start(
        language: String,
        onListeningChanged: (Boolean) -> Unit,
        onTextChanged: (String) -> Unit,
        onFinished: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (worker?.isActive == true) return
        stopRequested.set(false)
        worker = scope.launch {
            var session = 0L
            var recorder: AudioRecord? = null
            var listeningStarted = false
            val transcript = StreamingTranscript(onTextChanged)
            try {
                val modelFiles = TinyAsrModelFiles.ensure(language)
                if (stopRequested.get()) return@launch
                val models = loadModels(modelFiles)
                session = TinyAsrNative.createSession(models, modelFiles.languageCode)
                if (stopRequested.get()) return@launch

                val minBufferSize = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                check(minBufferSize > 0) { "Could not initialize microphone audio format" }
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBufferSize, SAMPLE_RATE / 2)
                )
                check(recorder.state == AudioRecord.STATE_INITIALIZED) {
                    "Could not initialize microphone recording"
                }
                audioRecord = recorder
                recorder.startRecording()
                listeningStarted = true
                withContext(Dispatchers.Main) { onListeningChanged(true) }

                val shorts = ShortArray(SAMPLES_PER_READ)
                val floats = FloatArray(SAMPLES_PER_READ)
                while (!stopRequested.get()) {
                    val count = recorder.read(shorts, 0, shorts.size, AudioRecord.READ_BLOCKING)
                    if (count < 0) {
                        if (stopRequested.get()) break
                        error("Microphone recording failed ($count)")
                    }
                    for (i in 0 until count) {
                        floats[i] = shorts[i] / 32768f
                    }
                    if (count > 0) {
                        transcript.consume(TinyAsrNative.push(session, floats.copyOf(count)))
                    }
                }
                transcript.consume(TinyAsrNative.finish(session))
                val finalText = transcript.currentText()
                check(finalText.isNotBlank()) { "No speech detected" }
                withContext(Dispatchers.Main) { onFinished(finalText) }
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    onError(error.message ?: "TinyASR transcription failed")
                }
            } finally {
                if (session != 0L) TinyAsrNative.freeSession(session)
                if (recorder != null) {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        try {
                            recorder.stop()
                        } catch (_: IllegalStateException) {
                            // The recorder can already be stopped by the user.
                        }
                    }
                    recorder.release()
                }
                audioRecord = null
                if (listeningStarted) {
                    withContext(Dispatchers.Main) { onListeningChanged(false) }
                }
            }
        }
    }

    fun stop() {
        stopRequested.set(true)
        val recorder = audioRecord ?: return
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
            try {
                recorder.stop()
            } catch (_: IllegalStateException) {
                // The worker may have released the recorder while stop was requested.
            }
        }
    }

    fun close() {
        stop()
        val currentWorker = worker
        if (currentWorker == null) {
            releaseModels()
            scope.cancel()
        } else {
            currentWorker.invokeOnCompletion {
                scope.launch {
                    releaseModels()
                    scope.cancel()
                }
            }
        }
    }

    private fun loadModels(files: ModelFiles): Long {
        if (loadedModelPack != files.modelPack || modelHandle == 0L) {
            if (modelHandle != 0L) TinyAsrNative.freeModels(modelHandle)
            modelHandle = TinyAsrNative.loadModels(files.asr.absolutePath, files.vad.absolutePath)
            loadedModelPack = files.modelPack
        }
        return modelHandle
    }

    private fun releaseModels() {
        if (modelHandle != 0L) {
            TinyAsrNative.freeModels(modelHandle)
            modelHandle = 0L
            loadedModelPack = null
        }
    }

    private class StreamingTranscript(private val onTextChanged: (String) -> Unit) {
        private var committed = ""
        private var partial = ""
        private var lastReported = ""

        fun consume(json: String) {
            if (json.isBlank()) return
            val events = Json.parseToJsonElement(json) as? JsonArray ?: return
            events.forEach { eventElement ->
                val event = eventElement as? JsonObject ?: return@forEach
                when (event["type"]?.jsonPrimitive?.contentOrNull) {
                    "commit" -> {
                        committed = appendText(committed, wordsText(event["words"]?.jsonArray))
                        partial = ""
                    }
                    "replace" -> {
                        committed = wordsText(event["words"]?.jsonArray)
                        partial = ""
                    }
                    "partial" -> {
                        partial = appendText(
                            wordsText(event["open"]?.jsonArray),
                            wordsText(event["tail"]?.jsonArray)
                        )
                    }
                }
            }
            val current = currentText()
            if (current != lastReported) {
                lastReported = current
                onTextChanged(current)
            }
        }

        fun currentText(): String = appendText(committed, partial).trim()

        private fun wordsText(words: JsonArray?): String {
            if (words == null) return ""
            val result = StringBuilder()
            words.forEach { wordElement ->
                val word = wordElement as? JsonObject ?: return@forEach
                val text = word["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (text.isBlank()) return@forEach
                val joinsPrevious = word["join"]?.jsonPrimitive?.booleanOrNull == true
                if (result.isNotEmpty() && !joinsPrevious && !result.endsWith("\n")) result.append(' ')
                result.append(text)
            }
            return result.toString()
        }

        private fun appendText(first: String, second: String): String = when {
            first.isBlank() -> second
            second.isBlank() -> first
            first.endsWith("\n") || second.startsWith("\n") -> first + second
            else -> "$first $second"
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val SAMPLES_PER_READ = 4_096
    }
}

private object TinyAsrNative {
    init {
        System.loadLibrary("tinyasr_jni")
    }

    @JvmStatic external fun loadModels(asrPath: String, vadPath: String): Long
    @JvmStatic external fun createSession(models: Long, language: String): Long
    @JvmStatic external fun push(session: Long, pcm: FloatArray): String
    @JvmStatic external fun finish(session: Long): String
    @JvmStatic external fun freeSession(session: Long)
    @JvmStatic external fun freeModels(models: Long)
}

private object TinyAsrModelFiles {
    private const val MODEL_REVISION = "39021c5372df3d311c9968583c60331e03ab097b"
    private const val MODEL_BASE_URL =
        "https://raw.githubusercontent.com/dkaraush/tinyasr/$MODEL_REVISION/models"

    private val modelByLanguage = mapOf(
        "am" to "am",
        "ar" to "ar",
        "be" to "be",
        "bg" to "bg-sr-hr-bs-sl-mk",
        "sr" to "bg-sr-hr-bs-sl-mk",
        "hr" to "bg-sr-hr-bs-sl-mk",
        "bs" to "bg-sr-hr-bs-sl-mk",
        "sl" to "bg-sr-hr-bs-sl-mk",
        "mk" to "bg-sr-hr-bs-sl-mk",
        "bn" to "bn",
        "el" to "el",
        "en" to "en-es-it-pt",
        "es" to "en-es-it-pt",
        "it" to "en-es-it-pt",
        "pt" to "en-es-it-pt",
        "fa" to "fa",
        "km" to "en-km",
        "ru" to "en-ru-uk",
        "uk" to "en-ru-uk",
        "fr" to "fr-de",
        "de" to "fr-de",
        "gu" to "gu-bn-pa-si-or-as",
        "pa" to "gu-bn-pa-si-or-as",
        "si" to "gu-bn-pa-si-or-as",
        "or" to "gu-bn-pa-si-or-as",
        "as" to "gu-bn-pa-si-or-as",
        "he" to "he",
        "hi" to "hi-mr-ur",
        "mr" to "hi-mr-ur",
        "ur" to "hi-mr-ur",
        "hu" to "hu-fi-et",
        "fi" to "hu-fi-et",
        "et" to "hu-fi-et",
        "id" to "id-ms",
        "ms" to "id-ms",
        "ja" to "ja",
        "ka" to "ka-hy",
        "hy" to "ka-hy",
        "kk" to "kk-ky",
        "ky" to "kk-ky",
        "ko" to "ko",
        "ku" to "ku",
        "lt" to "lt-lv",
        "lv" to "lt-lv",
        "mn" to "mn",
        "my" to "my",
        "nl" to "nl-sv-no-da-is-af",
        "sv" to "nl-sv-no-da-is-af",
        "no" to "nl-sv-no-da-is-af",
        "da" to "nl-sv-no-da-is-af",
        "is" to "nl-sv-no-da-is-af",
        "af" to "nl-sv-no-da-is-af",
        "pl" to "pl-cs-sk",
        "cs" to "pl-cs-sk",
        "sk" to "pl-cs-sk",
        "ro" to "ro-sq",
        "sq" to "ro-sq",
        "ta" to "ta-te-kn-ml",
        "te" to "ta-te-kn-ml",
        "kn" to "ta-te-kn-ml",
        "ml" to "ta-te-kn-ml",
        "tg" to "tg",
        "th" to "th-lo",
        "lo" to "th-lo",
        "tk" to "tk",
        "tr" to "tr-az",
        "az" to "tr-az",
        "tt" to "tt-ba",
        "ba" to "tt-ba",
        "uz" to "uz",
        "vi" to "vi",
        "yue" to "yue",
        "zh" to "zh"
    )

    data class ModelFiles(val modelPack: String, val languageCode: String, val asr: java.io.File, val vad: java.io.File)

    suspend fun ensure(language: String): ModelFiles = withContext(Dispatchers.IO) {
        val languageCode = speechLanguageTag(language).lowercase().substringBefore('-')
        require(languageCode.isNotBlank()) { "Set a supported speech language in Settings before using TinyASR." }
        val modelPack = modelByLanguage[languageCode]
            ?: error("TinyASR does not have a model for $language. Choose Whisper or use a supported language.")
        val context = androidAppContext ?: error("TinyASR is unavailable before the app starts.")
        val directory = java.io.File(context.filesDir, "tinyasr").apply { mkdirs() }
        val asr = java.io.File(directory, "$modelPack.tzf")
        val vad = java.io.File(directory, "silero_vad.onnx")
        if (!asr.isFile || asr.length() == 0L) {
            downloadGzip("$MODEL_BASE_URL/$modelPack.tzf.gz", asr)
        }
        if (!vad.isFile || vad.length() == 0L) {
            downloadGzip("$MODEL_BASE_URL/silero_vad.onnx.gz", vad)
        }
        ModelFiles(modelPack, languageCode, asr, vad)
    }

    private fun downloadGzip(url: String, destination: java.io.File) {
        val temporary = java.io.File(destination.parentFile, "${destination.name}.part")
        try {
            val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            connection.connectTimeout = 30_000
            connection.readTimeout = 180_000
            connection.instanceFollowRedirects = true
            try {
                val status = connection.responseCode
                check(status in 200..299) { "TinyASR model download failed with HTTP $status" }
                java.util.zip.GZIPInputStream(BufferedInputStream(connection.inputStream)).use { input ->
                    BufferedOutputStream(temporary.outputStream()).use { output ->
                        input.copyTo(output)
                    }
                }
            } finally {
                connection.disconnect()
            }
            check(temporary.length() > 0L) { "TinyASR model download was empty" }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                check(destination.length() == temporary.length()) { "Could not store TinyASR model" }
                check(temporary.delete()) { "Could not finish saving TinyASR model" }
            }
        } catch (error: Exception) {
            temporary.delete()
            throw IllegalStateException(
                error.message ?: "Could not download TinyASR models. Check your internet connection.",
                error
            )
        }
    }
}
