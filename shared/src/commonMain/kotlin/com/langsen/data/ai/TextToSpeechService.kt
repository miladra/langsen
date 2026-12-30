package com.langsen.data.ai

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.PracticeTtsAudio
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.repository.AISettingsRepository
import com.langsen.platform.TextToSpeech
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MAX_CACHED_GEMINI_AUDIO = 32

private data class GeminiSpeechCacheKey(
    val text: String,
    val language: String
)

class TextToSpeechService(
    private val settingsRepository: AISettingsRepository,
    private val deviceSpeech: TextToSpeech,
    private val geminiTtsClient: GeminiTtsClient
) {
    private val geminiAudioCache = linkedMapOf<GeminiSpeechCacheKey, PracticeTtsAudio>()
    private val geminiAudioCacheMutex = Mutex()

    suspend fun speak(
        text: String,
        language: String,
        cachedAudio: PracticeTtsAudio? = null
    ): PracticeTtsAudio {
        val settings = settingsRepository.getAISettings()
        if (settings?.speechEngine != SpeechEngine.GEMINI) {
            val audio = deviceSpeech.synthesize(text, language)
            deviceSpeech.playRecording(audio)
            return PracticeTtsAudio(audio, SpeechEngine.DEVICE)
        }

        val cacheKey = GeminiSpeechCacheKey(text, language)
        val audio = geminiAudioCacheMutex.withLock {
            val cached = cachedAudio?.takeIf { it.engine == SpeechEngine.GEMINI }
                ?: geminiAudioCache[cacheKey]
            if (cached != null) {
                geminiAudioCache[cacheKey] = cached
                cached
            } else {
                val apiKey = settings.credentials[AIProvider.GEMINI]?.apiKey.orEmpty()
                if (apiKey.isBlank()) {
                    error("Add a Gemini API key in Settings to use Gemini TTS.")
                }
                val generated = PracticeTtsAudio(
                    geminiTtsClient.synthesize(text, language, apiKey).wavData,
                    SpeechEngine.GEMINI
                )
                geminiAudioCache[cacheKey] = generated
                while (geminiAudioCache.size > MAX_CACHED_GEMINI_AUDIO) {
                    geminiAudioCache.remove(geminiAudioCache.keys.first())
                }
                generated
            }
        }
        deviceSpeech.playAudio(audio.bytes)
        return audio
    }

    fun stop() = deviceSpeech.stop()

    fun playRecording(audioData: ByteArray) = deviceSpeech.playRecording(audioData)

    fun isRecordingPlaying(): Boolean = deviceSpeech.isRecordingPlaying()

    fun isAvailable(): Boolean = deviceSpeech.isAvailable()
}
