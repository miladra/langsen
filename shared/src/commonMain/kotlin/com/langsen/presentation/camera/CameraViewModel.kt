package com.langsen.presentation.camera

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.langsen.platform.CameraController
import com.langsen.platform.TextRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CameraViewModel(
    val cameraController: CameraController,
    private val textRecognizer: TextRecognizer
) {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    private val _ocrResult = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val ocrResult: SharedFlow<String> = _ocrResult.asSharedFlow()

    fun onPhotoCaptured(bytes: ByteArray) =
        _state.update { it.copy(capturedImageBytes = bytes, userRotationDegrees = 0, cropStart = null, cropEnd = null, error = null) }

    fun onCropStart(offset: Offset) =
        _state.update { it.copy(cropStart = offset, cropEnd = offset) }

    fun onCropUpdate(offset: Offset) =
        _state.update { it.copy(cropEnd = offset) }

    fun onCropEnd() { /* drag finished — state already holds final cropEnd */ }

    fun onRotate() {
        val s = _state.value
        val bytes = s.capturedImageBytes ?: return
        // Bake the 90° rotation into the stored bytes so cropToBytes always receives
        // correctly-oriented pixels. Clear the crop selection since it no longer applies.
        val rotated = textRecognizer.rotateBytes(bytes, 90)
        _state.update { it.copy(
            capturedImageBytes = rotated,
            userRotationDegrees = (s.userRotationDegrees + 90) % 360,
            cropStart = null,
            cropEnd = null
        ) }
    }

    fun onExtract(imageWidth: Int, imageHeight: Int, containerWidth: Int, containerHeight: Int) {
        val s = _state.value
        val start = s.cropStart ?: return
        val end = s.cropEnd ?: return
        val bytes = s.capturedImageBytes ?: return

        // Compute rendered image rect inside the container (ContentScale.Fit, centred)
        val imageAspect = imageWidth.toFloat() / imageHeight
        val containerAspect = containerWidth.toFloat() / containerHeight
        val (renderedW, renderedH) = if (imageAspect > containerAspect) {
            containerWidth.toFloat() to (containerWidth / imageAspect)
        } else {
            (containerHeight * imageAspect) to containerHeight.toFloat()
        }
        val offsetX = (containerWidth - renderedW) / 2f
        val offsetY = (containerHeight - renderedH) / 2f

        // Map screen rect to image coords
        val scaleX = imageWidth / renderedW
        val scaleY = imageHeight / renderedH
        val cropRect = Rect(
            left = ((minOf(start.x, end.x) - offsetX) * scaleX).coerceIn(0f, imageWidth.toFloat()),
            top = ((minOf(start.y, end.y) - offsetY) * scaleY).coerceIn(0f, imageHeight.toFloat()),
            right = ((maxOf(start.x, end.x) - offsetX) * scaleX).coerceIn(0f, imageWidth.toFloat()),
            bottom = ((maxOf(start.y, end.y) - offsetY) * scaleY).coerceIn(0f, imageHeight.toFloat())
        )

        _state.update { it.copy(isExtracting = true, error = null) }
        scope.launch {
            runCatching {
                val croppedBytes = textRecognizer.cropToBytes(bytes, cropRect)
                textRecognizer.recognizeText(croppedBytes, null)
            }.fold(
                onSuccess = { text ->
                    if (text.isBlank()) {
                        _state.update {
                            it.copy(isExtracting = false, error = "No text found. Try adjusting the crop.")
                        }
                    } else {
                        _state.update { it.copy(isExtracting = false) }
                        _ocrResult.emit(text)
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            isExtracting = false,
                            error = error.message ?: "Could not read text from image"
                        )
                    }
                }
            )
        }
    }

    fun onRetake() =
        _state.update { CameraState() }

    fun onErrorShown() =
        _state.update { it.copy(error = null) }

    fun reset() {
        _state.update { CameraState() }
    }

    fun cancel() {
        scope.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }
}
