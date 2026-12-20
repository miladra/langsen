package com.langsen.platform

import androidx.compose.ui.geometry.Rect

actual class TextRecognizer {
    actual suspend fun recognizeText(imageBytes: ByteArray, cropRect: Rect?): String {
        throw NotImplementedError("Not implemented on iOS")
    }
    actual fun cropToBytes(imageBytes: ByteArray, cropRect: Rect): ByteArray {
        throw NotImplementedError("Not implemented on iOS")
    }
    actual fun rotateBytes(imageBytes: ByteArray, degrees: Int): ByteArray = imageBytes
    actual fun close() {}
}
