package com.langsen.platform

expect class AudioRecorder() {
    fun start()
    fun stop(): ByteArray
    fun isRecording(): Boolean
}
