package com.langsen.platform

actual class AudioRecorder {
    actual fun start() {}
    actual fun stop(): ByteArray = ByteArray(0)
    actual fun isRecording(): Boolean = false
}
