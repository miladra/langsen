package com.langsen.platform

expect class TextToSpeech {
    suspend fun synthesize(text: String, language: String): ByteArray
    fun playAudio(wavData: ByteArray)
    fun playRecording(audioData: ByteArray)
    fun isRecordingPlaying(): Boolean
    fun stop()
    fun isAvailable(): Boolean
}
