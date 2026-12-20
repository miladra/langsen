package com.langsen.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechBoundary.AVSpeechBoundaryImmediate
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.Foundation.NSData
import kotlinx.coroutines.suspendCancellableCoroutine

actual class TextToSpeech {
    private val synthesizer = AVSpeechSynthesizer()
    private var audioPlayer: AVAudioPlayer? = null

    actual suspend fun synthesize(text: String, language: String): ByteArray {
        val utterance = AVSpeechUtterance(string = text)
        val languageTag = speechLanguageTag(language)
        require(languageTag.isNotBlank()) {
            "Could not identify the deck language '$language' for device speech."
        }
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage(languageTag)
            ?: error("The device does not have a speech voice for '$language'.")
        utterance.rate = 0.45f

        return suspendCancellableCoroutine { continuation ->
            val chunks = mutableListOf<ByteArray>()
            var sampleRate = 0
            var finished = false
            continuation.invokeOnCancellation {
                synthesizer.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
            }
            synthesizer.writeUtterance(utterance) { audioBuffer ->
                if (!continuation.isActive || finished) return@writeUtterance
                val pcmBuffer = audioBuffer as? AVAudioPCMBuffer
                if (pcmBuffer == null) {
                    finished = true
                    continuation.resumeWith(
                        Result.failure(IllegalStateException("Device speech returned an unsupported audio buffer."))
                    )
                } else if (pcmBuffer.frameLength == 0u) {
                    finished = true
                    val result = runCatching {
                        require(chunks.isNotEmpty() && sampleRate > 0) {
                            "Device speech returned no audio."
                        }
                        pcmChunksToWav(chunks, sampleRate)
                    }
                    continuation.resumeWith(result)
                } else {
                    runCatching {
                        if (sampleRate == 0) sampleRate = pcmBuffer.format.sampleRate.toInt()
                        pcmBufferToMono16(pcmBuffer)
                    }.fold(
                        onSuccess = chunks::add,
                        onFailure = {
                            finished = true
                            continuation.resumeWith(Result.failure(it))
                        }
                    )
                }
            }
        }
    }

    actual fun playAudio(wavData: ByteArray) {
        require(wavData.size >= 44) { "Gemini TTS returned an invalid WAV audio file." }
        playAudioData(wavData)
    }

    actual fun playRecording(audioData: ByteArray) {
        require(audioData.isNotEmpty()) { "The saved recording is empty." }
        playAudioData(audioData)
    }

    actual fun isRecordingPlaying(): Boolean = audioPlayer?.playing == true

    private fun playAudioData(audioData: ByteArray) {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        audioPlayer?.stop()
        val data = audioData.usePinned {
            NSData.create(bytes = it.addressOf(0), length = audioData.size.toULong())
        }
        audioPlayer = AVAudioPlayer(data = data, error = null)
            ?: error("Could not initialize Gemini TTS audio playback.")
        if (!audioPlayer!!.play()) {
            audioPlayer = null
            error("Could not play Gemini TTS audio.")
        }
    }

    actual fun stop() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        audioPlayer?.stop()
        audioPlayer = null
    }

    actual fun isAvailable(): Boolean = true

    private fun pcmBufferToMono16(buffer: AVAudioPCMBuffer): ByteArray {
        val frameCount = buffer.frameLength.toInt()
        val channelCount = buffer.format.channelCount.toInt()
        require(frameCount > 0 && channelCount > 0) { "Device speech returned an empty audio buffer." }
        val output = ByteArray(frameCount * 2)
        val floatChannels = buffer.floatChannelData
        val int16Channels = buffer.int16ChannelData

        for (frame in 0 until frameCount) {
            val sample = when {
                floatChannels != null -> {
                    (0 until channelCount).sumOf { channel ->
                        floatChannels[channel]!![frame].toDouble()
                    }.div(channelCount).coerceIn(-1.0, 1.0)
                }
                int16Channels != null -> {
                    (0 until channelCount).sumOf { channel ->
                        int16Channels[channel]!![frame].toInt().toDouble()
                    }.div(channelCount).coerceIn(-32768.0, 32767.0) / 32768.0
                }
                else -> error("Device speech returned an unsupported PCM format.")
            }
            val pcmSample = if (sample < 0) (sample * 32768.0).toInt() else (sample * 32767.0).toInt()
            output[frame * 2] = pcmSample.toByte()
            output[frame * 2 + 1] = (pcmSample shr 8).toByte()
        }
        return output
    }

    private fun pcmChunksToWav(chunks: List<ByteArray>, sampleRate: Int): ByteArray {
        val pcmSize = chunks.sumOf { it.size }
        val wav = ByteArray(44 + pcmSize)
        fun writeAscii(offset: Int, value: String) {
            value.encodeToByteArray().copyInto(wav, offset)
        }
        fun writeInt(offset: Int, value: Int) {
            repeat(4) { index -> wav[offset + index] = (value ushr (index * 8)).toByte() }
        }
        fun writeShort(offset: Int, value: Int) {
            wav[offset] = value.toByte()
            wav[offset + 1] = (value ushr 8).toByte()
        }

        writeAscii(0, "RIFF")
        writeInt(4, 36 + pcmSize)
        writeAscii(8, "WAVE")
        writeAscii(12, "fmt ")
        writeInt(16, 16)
        writeShort(20, 1)
        writeShort(22, 1)
        writeInt(24, sampleRate)
        writeInt(28, sampleRate * 2)
        writeShort(32, 2)
        writeShort(34, 16)
        writeAscii(36, "data")
        writeInt(40, pcmSize)
        var offset = 44
        chunks.forEach { chunk ->
            chunk.copyInto(wav, offset)
            offset += chunk.size
        }
        return wav
    }
}
