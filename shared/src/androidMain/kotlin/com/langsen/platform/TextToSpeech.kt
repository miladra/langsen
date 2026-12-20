package com.langsen.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaPlayer
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech as AndroidTTS
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

actual class TextToSpeech {
    private var tts: AndroidTTS? = null
    private var audioTrack: AudioTrack? = null
    private var recordingPlayer: MediaPlayer? = null
    private var recordingFile: File? = null
    private val pendingSynthesis = ConcurrentHashMap<String, PendingSynthesis>()
    private var ready = false

    private data class PendingSynthesis(
        val file: File,
        val continuation: CancellableContinuation<File>
    )

    init {
        val ctx = androidAppContext
        if (ctx != null) {
            tts = AndroidTTS(ctx) { status ->
                if (status == AndroidTTS.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) = Unit

                        override fun onDone(utteranceId: String) {
                            finishSynthesis(utteranceId)
                        }

                        override fun onError(utteranceId: String) {
                            finishSynthesis(
                                utteranceId,
                                IllegalStateException("Device speech synthesis failed.")
                            )
                        }
                    })
                    ready = true
                }
            }
        }
    }

    actual suspend fun synthesize(text: String, language: String): ByteArray {
        require(ready) { "Device speech is not ready." }
        val engine = tts ?: error("Device speech is unavailable.")
        val context = androidAppContext ?: error("Audio synthesis is unavailable.")
        val languageTag = speechLanguageTag(language)
        val locale = if (languageTag.isNotBlank()) {
            Locale.forLanguageTag(languageTag)
        } else {
            Locale.getAvailableLocales().firstOrNull {
                it.language.isNotBlank() &&
                    it.country.isEmpty() &&
                    it.getDisplayLanguage(Locale.ENGLISH).equals(language.trim(), ignoreCase = true)
            } ?: error("Could not identify the deck language '$language' for device speech.")
        }
        require(engine.isLanguageAvailable(locale) >= AndroidTTS.LANG_AVAILABLE) {
            "The installed device speech engine does not support '$language'."
        }
        engine.language = locale
        engine.setSpeechRate(0.8f)

        val utteranceId = UUID.randomUUID().toString()
        val file = withContext(Dispatchers.IO) {
            File.createTempFile("device_tts_", ".wav", context.cacheDir)
        }
        try {
            val outputFile = suspendCancellableCoroutine<File> { continuation ->
                pendingSynthesis[utteranceId] = PendingSynthesis(file, continuation)
                continuation.invokeOnCancellation {
                    pendingSynthesis.remove(utteranceId)?.file?.delete()
                }
                val status = engine.synthesizeToFile(text, Bundle(), file, utteranceId)
                if (status != AndroidTTS.SUCCESS) {
                    finishSynthesis(
                        utteranceId,
                        IllegalStateException("Could not synthesize device speech audio.")
                    )
                }
            }
            return withContext(Dispatchers.IO) {
                outputFile.readBytes().also { audio ->
                    require(
                        audio.size >= 44 &&
                            audio.copyOfRange(0, 4).decodeToString() == "RIFF" &&
                            audio.copyOfRange(8, 12).decodeToString() == "WAVE"
                    ) { "Device speech returned an invalid WAV audio file." }
                }
            }
        } finally {
            withContext(Dispatchers.IO) { file.delete() }
        }
    }

    actual fun playAudio(wavData: ByteArray) {
        val pcm = parsePcmWav(wavData)
        stop()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(pcm.sampleRate)
                    .setChannelMask(
                        if (pcm.channelCount == 1) AudioFormat.CHANNEL_OUT_MONO
                        else AudioFormat.CHANNEL_OUT_STEREO
                    )
                    .build()
            )
            .setBufferSizeInBytes(pcm.dataSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED &&
            track.state != AudioTrack.STATE_NO_STATIC_DATA
        ) {
            track.release()
            error("Could not initialize audio playback.")
        }
        val written = track.write(wavData, pcm.dataOffset, pcm.dataSize, AudioTrack.WRITE_BLOCKING)
        if (written != pcm.dataSize || track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            error("Could not load Gemini TTS audio for playback.")
        }
        audioTrack = track
        track.setNotificationMarkerPosition(pcm.dataSize / (2 * pcm.channelCount))
        track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
            override fun onMarkerReached(track: AudioTrack) {
                if (audioTrack === track) audioTrack = null
                track.release()
            }

            override fun onPeriodicNotification(track: AudioTrack) = Unit
        })
        track.play()
    }

    actual fun playRecording(audioData: ByteArray) {
        require(audioData.isNotEmpty()) { "The saved recording is empty." }
        val context = androidAppContext ?: error("Audio playback is unavailable.")
        stop()

        val extension = if (
            audioData.size >= 4 && audioData.copyOfRange(0, 4).decodeToString() == "RIFF"
        ) ".wav" else ".m4a"
        val file = File.createTempFile("practice_speech_", extension, context.cacheDir)
        val player = MediaPlayer()
        var started = false
        try {
            file.writeBytes(audioData)
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener { completed ->
                if (recordingPlayer === completed) {
                    recordingPlayer = null
                    recordingFile?.delete()
                    recordingFile = null
                }
                completed.release()
            }
            player.setOnErrorListener { failed, _, _ ->
                if (recordingPlayer === failed) {
                    recordingPlayer = null
                    recordingFile?.delete()
                    recordingFile = null
                }
                failed.release()
                true
            }
            player.prepare()
            recordingPlayer = player
            recordingFile = file
            player.start()
            started = true
        } finally {
            if (!started) {
                if (recordingPlayer === player) recordingPlayer = null
                if (recordingFile == file) recordingFile = null
                player.release()
                file.delete()
            }
        }
    }

    actual fun isRecordingPlaying(): Boolean = recordingPlayer?.isPlaying == true

    actual fun stop() {
        tts?.stop()
        stopAudio()
        stopRecording()
    }

    actual fun isAvailable(): Boolean = ready

    private fun stopAudio() {
        audioTrack?.let { track ->
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.release()
        }
        audioTrack = null
    }

    private fun stopRecording() {
        val player = recordingPlayer
        recordingPlayer = null
        val file = recordingFile
        recordingFile = null
        if (player != null) {
            if (player.isPlaying) player.stop()
            player.release()
        }
        file?.delete()
    }

    private fun finishSynthesis(utteranceId: String, failure: Throwable? = null) {
        val pending = pendingSynthesis.remove(utteranceId) ?: return
        if (failure != null) {
            pending.file.delete()
            if (pending.continuation.isActive) {
                pending.continuation.resumeWithException(failure)
            }
        } else if (pending.continuation.isActive) {
            pending.continuation.resume(pending.file)
        } else {
            pending.file.delete()
        }
    }

    private data class PcmWav(
        val dataOffset: Int,
        val dataSize: Int,
        val sampleRate: Int,
        val channelCount: Int
    )

    private fun parsePcmWav(wavData: ByteArray): PcmWav {
        require(
            wavData.size >= 44 &&
                wavData.readAscii(0, 4) == "RIFF" &&
                wavData.readAscii(8, 4) == "WAVE"
        ) { "Gemini TTS returned an invalid WAV audio file." }

        var format: Int? = null
        var channelCount: Int? = null
        var sampleRate: Int? = null
        var bitsPerSample: Int? = null
        var dataOffset: Int? = null
        var dataSize: Int? = null
        var offset = 12

        while (offset + 8 <= wavData.size) {
            val chunkSize = wavData.readUInt32(offset + 4)
            val chunkDataOffset = offset + 8
            val chunkEnd = chunkDataOffset.toLong() + chunkSize
            require(chunkEnd <= wavData.size) { "Gemini TTS returned a truncated WAV file." }

            when (wavData.readAscii(offset, 4)) {
                "fmt " -> {
                    require(chunkSize >= 16) { "Gemini TTS returned an invalid WAV format chunk." }
                    format = wavData.readUInt16(chunkDataOffset)
                    channelCount = wavData.readUInt16(chunkDataOffset + 2)
                    val rate = wavData.readUInt32(chunkDataOffset + 4)
                    require(rate in 1..Int.MAX_VALUE.toLong()) {
                        "Gemini TTS returned an unsupported WAV sample rate."
                    }
                    sampleRate = rate.toInt()
                    bitsPerSample = wavData.readUInt16(chunkDataOffset + 14)
                }
                "data" -> {
                    dataOffset = chunkDataOffset
                    dataSize = chunkSize.toInt()
                }
            }
            offset = (chunkEnd + (chunkSize and 1L)).toInt()
        }

        val channels = channelCount ?: error("Gemini TTS WAV file has no channel configuration.")
        require(format == 1 && bitsPerSample == 16 && channels in 1..2) {
            "Gemini TTS returned unsupported WAV audio. Expected 16-bit PCM."
        }
        val audioOffset = dataOffset ?: error("Gemini TTS WAV file has no audio data.")
        val audioSize = dataSize ?: error("Gemini TTS WAV file has no audio data.")
        val rate = sampleRate ?: error("Gemini TTS WAV file has no sample rate.")
        require(audioSize > 0) { "Gemini TTS returned empty audio." }
        return PcmWav(audioOffset, audioSize, rate, channels)
    }

    private fun ByteArray.readAscii(offset: Int, length: Int): String =
        copyOfRange(offset, offset + length).decodeToString()

    private fun ByteArray.readUInt16(offset: Int): Int =
        (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

    private fun ByteArray.readUInt32(offset: Int): Long =
        (this[offset].toLong() and 0xff) or
            ((this[offset + 1].toLong() and 0xff) shl 8) or
            ((this[offset + 2].toLong() and 0xff) shl 16) or
            ((this[offset + 3].toLong() and 0xff) shl 24)
}
