package com.langsen.data.ai

import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.PracticeTtsAudio
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.repository.AISettingsRepository
import com.langsen.platform.TextToSpeech

class TextToSpeechService(
    private val settingsRepository: AISettingsRepository,
    private val deviceSpeech: TextToSpeech,
    private val geminiTtsClient: GeminiTtsClient
) {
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

        if (cachedAudio?.engine == SpeechEngine.GEMINI) {
            deviceSpeech.playAudio(cachedAudio.bytes)
            return cachedAudio
        }

        val apiKey = settings.credentials[AIProvider.GEMINI]?.apiKey.orEmpty()
        if (apiKey.isBlank()) {
            error("Add a Gemini API key in Settings to use Gemini TTS.")
        }
        val audio = geminiTtsClient.synthesize(text, language, apiKey)
        deviceSpeech.playAudio(audio.wavData)
        return PracticeTtsAudio(audio.wavData, SpeechEngine.GEMINI)
    }

    fun stop() = deviceSpeech.stop()

    fun playRecording(audioData: ByteArray) = deviceSpeech.playRecording(audioData)

    fun isRecordingPlaying(): Boolean = deviceSpeech.isRecordingPlaying()

    fun isAvailable(): Boolean = deviceSpeech.isAvailable()
}
