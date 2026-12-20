package com.langsen.platform

import androidx.compose.ui.geometry.Rect

expect class TextRecognizer() {
    suspend fun recognizeText(imageBytes: ByteArray, cropRect: Rect?): String
    fun cropToBytes(imageBytes: ByteArray, cropRect: Rect): ByteArray
    fun rotateBytes(imageBytes: ByteArray, degrees: Int): ByteArray
    fun close()
}
