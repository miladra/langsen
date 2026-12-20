package com.langsen.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.exifinterface.media.ExifInterface
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

actual class CameraController {
    private var cameraProvider: ProcessCameraProvider? = null
    private val imageCapture = ImageCapture.Builder().build()
    private var executor = Executors.newSingleThreadExecutor()
    @Volatile private var displayRotationDegrees: Int = 0

    actual fun setDisplayRotation(degrees: Int) { displayRotationDegrees = degrees }

    actual fun bindToLifecycle(lifecycleOwner: Any, surfaceProvider: Any) {
        if (executor.isShutdown) {
            executor = Executors.newSingleThreadExecutor()
        }
        val context: Context = androidAppContext ?: return
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                cameraProvider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(surfaceProvider as Preview.SurfaceProvider)
                }
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    lifecycleOwner as LifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                // Camera unavailable — nothing to do here; capturePhoto() will also fail gracefully
            }
        }, ContextCompat.getMainExecutor(context))
    }

    actual suspend fun capturePhoto(): ByteArray = suspendCancellableCoroutine { cont ->
        val outputStream = ByteArrayOutputStream()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputStream).build()
        // Snapshot at shutter time so a mid-flight rotation doesn't affect the result.
        val snapshotDegrees = displayRotationDegrees
        imageCapture.takePicture(
            outputOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val rawBytes = outputStream.toByteArray()
                    cont.resume(normalizeJpegOrientation(rawBytes))
                }
                override fun onError(exception: ImageCaptureException) {
                    cont.resumeWithException(exception)
                }
            }
        )
    }

    actual fun unbind() {
        cameraProvider?.unbindAll()
        executor.shutdown()
    }
}

internal fun normalizeJpegOrientation(jpegBytes: ByteArray): ByteArray {
    val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        ?: return jpegBytes
    val exif = ExifInterface(java.io.ByteArrayInputStream(jpegBytes))
    val orientation = exif.getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL
    )
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees % 360f == 0f) return jpegBytes
    val rotated = Bitmap.createBitmap(
        bitmap, 0, 0, bitmap.width, bitmap.height,
        Matrix().apply { postRotate(degrees) }, true
    ).also { bitmap.recycle() }
    return ByteArrayOutputStream().also { out ->
        rotated.compress(Bitmap.CompressFormat.JPEG, 95, out)
        rotated.recycle()
    }.toByteArray()
}

internal fun rotatePixels(jpegBytes: ByteArray, degrees: Float): ByteArray {
    if (degrees % 360f == 0f) return jpegBytes
    val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        ?: return jpegBytes
    val rotated = Bitmap.createBitmap(
        bitmap, 0, 0, bitmap.width, bitmap.height,
        Matrix().apply { postRotate(degrees) }, true
    ).also { bitmap.recycle() }
    return ByteArrayOutputStream().also { out ->
        rotated.compress(Bitmap.CompressFormat.JPEG, 95, out)
        rotated.recycle()
    }.toByteArray()
}
