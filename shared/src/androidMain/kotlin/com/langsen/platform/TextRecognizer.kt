package com.langsen.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.ui.geometry.Rect
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

actual class TextRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    actual suspend fun recognizeText(imageBytes: ByteArray, cropRect: Rect?): String =
        suspendCancellableCoroutine { cont ->
            val full: Bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                ?: run {
                    cont.resumeWithException(IllegalStateException("Failed to decode captured image"))
                    return@suspendCancellableCoroutine
                }
            val bitmap: Bitmap = if (cropRect != null) {
                val x = cropRect.left.toInt().coerceIn(0, full.width - 1)
                val y = cropRect.top.toInt().coerceIn(0, full.height - 1)
                val w = (cropRect.width.toInt()).coerceIn(1, full.width - x)
                val h = (cropRect.height.toInt()).coerceIn(1, full.height - y)
                Bitmap.createBitmap(full, x, y, w, h).also { full.recycle() }
            } else {
                full
            }
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { result -> cont.resume(result.text) }
                .addOnFailureListener { e -> cont.resumeWithException(e) }
        }

    actual fun cropToBytes(imageBytes: ByteArray, cropRect: Rect): ByteArray {
        val full = decodeWithCorrectOrientation(imageBytes)
            ?: error("Failed to decode image")
        val x = cropRect.left.toInt().coerceIn(0, full.width - 1)
        val y = cropRect.top.toInt().coerceIn(0, full.height - 1)
        val w = cropRect.width.toInt().coerceIn(1, full.width - x)
        val h = cropRect.height.toInt().coerceIn(1, full.height - y)
        val cropped = Bitmap.createBitmap(full, x, y, w, h).also { full.recycle() }
        return ByteArrayOutputStream().also { out ->
            cropped.compress(Bitmap.CompressFormat.JPEG, 85, out)
            cropped.recycle()
        }.toByteArray()
    }

    actual fun rotateBytes(imageBytes: ByteArray, degrees: Int): ByteArray =
        rotatePixels(imageBytes, degrees.toFloat())

    actual fun close() { recognizer.close() }
}

private fun decodeWithCorrectOrientation(imageBytes: ByteArray): Bitmap? {
    val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return null
    val exif = ExifInterface(ByteArrayInputStream(imageBytes))
    val orientation = exif.getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
    )
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        .also { bitmap.recycle() }
}
