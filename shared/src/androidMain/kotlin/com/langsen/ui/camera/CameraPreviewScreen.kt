package com.langsen.ui.camera

import android.graphics.BitmapFactory
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.langsen.presentation.camera.CameraViewModel
import com.langsen.presentation.translation.TranslationViewModel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun CameraPreviewScreen(
    onBack: () -> Unit,
    viewModel: CameraViewModel = koinInject(),
    translationViewModel: TranslationViewModel = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.ocrResult.collect { text ->
            viewModel.reset()
            translationViewModel.onOcrTextReceived(text)
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.cancel()
            viewModel.cameraController.unbind()
        }
    }

    if (state.capturedImageBytes == null) {
        CameraLivePreview(
            onCapture = { bytes -> viewModel.onPhotoCaptured(bytes) },
            onCameraError = { onBack() },
            viewModel = viewModel,
            lifecycleOwner = lifecycleOwner
        )
    } else {
        CropOverlayScreen(
            imageBytes = state.capturedImageBytes!!,
            userRotationDegrees = state.userRotationDegrees,
            cropStart = state.cropStart,
            cropEnd = state.cropEnd,
            isExtracting = state.isExtracting,
            error = state.error,
            onCropStart = viewModel::onCropStart,
            onCropUpdate = viewModel::onCropUpdate,
            onCropEnd = viewModel::onCropEnd,
            onRotate = viewModel::onRotate,
            onExtract = { imageW, imageH, containerW, containerH ->
                viewModel.onExtract(imageW, imageH, containerW, containerH)
            },
            onRetake = viewModel::onRetake
        )
    }
}

@Composable
private fun CameraLivePreview(
    onCapture: (ByteArray) -> Unit,
    onCameraError: () -> Unit,
    viewModel: CameraViewModel,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {
    val scope = rememberCoroutineScope()
    var isCapturing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).also { previewView ->
                    viewModel.cameraController.bindToLifecycle(lifecycleOwner, previewView.surfaceProvider)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Button(
            onClick = {
                if (!isCapturing) {
                    isCapturing = true
                    // Snap the display rotation at shutter time so CameraController can
                    // rotate sensor-orientation pixels upright before storing them.
                    @Suppress("DEPRECATION")
                    val surfaceRotation = (context.getSystemService(android.content.Context.WINDOW_SERVICE)
                            as android.view.WindowManager).defaultDisplay.rotation
                    val degrees = when (surfaceRotation) {
                        Surface.ROTATION_90  -> 90
                        Surface.ROTATION_180 -> 180
                        Surface.ROTATION_270 -> 270
                        else                 -> 0
                    }
                    viewModel.cameraController.setDisplayRotation(degrees)
                    scope.launch {
                        runCatching { viewModel.cameraController.capturePhoto() }.fold(
                            onSuccess = { bytes -> onCapture(bytes) },
                            onFailure = { onCameraError() }
                        )
                        isCapturing = false
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        ) {
            if (isCapturing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Capture")
            }
        }
    }
}

@Composable
private fun CropOverlayScreen(
    imageBytes: ByteArray,
    userRotationDegrees: Int,
    cropStart: Offset?,
    cropEnd: Offset?,
    isExtracting: Boolean,
    error: String?,
    onCropStart: (Offset) -> Unit,
    onCropUpdate: (Offset) -> Unit,
    onCropEnd: () -> Unit,
    onRotate: () -> Unit,
    onExtract: (imageW: Int, imageH: Int, containerW: Int, containerH: Int) -> Unit,
    onRetake: () -> Unit
) {
    // Bytes are always pixel-upright: CameraController rotated them at capture time,
    // and onRotate bakes each 90° tap back into the stored bytes. Decode straight.
    val bitmap = remember(imageBytes, userRotationDegrees) {
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
    }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { containerSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset -> onCropStart(offset) },
                        onDrag = { change, _ -> onCropUpdate(change.position) },
                        onDragEnd = { onCropEnd() },
                        onDragCancel = { onCropEnd() }
                    )
                }
        )

        if (cropStart != null && cropEnd != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val left = minOf(cropStart.x, cropEnd.x)
                val top = minOf(cropStart.y, cropEnd.y)
                val right = maxOf(cropStart.x, cropEnd.x)
                val bottom = maxOf(cropStart.y, cropEnd.y)
                val dimColor = Color.Black.copy(alpha = 0.45f)
                drawRect(dimColor, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
                drawRect(dimColor, topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
                drawRect(dimColor, topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(left, bottom - top))
                drawRect(dimColor, topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, bottom - top))
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRetake, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Replay, contentDescription = "Retake")
                }
                OutlinedButton(onClick = onRotate, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90°")
                }
                Button(
                    onClick = {
                        if (containerSize != IntSize.Zero) {
                            onExtract(bitmap.width, bitmap.height, containerSize.width, containerSize.height)
                        }
                    },
                    enabled = cropStart != null && cropEnd != null && !isExtracting,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isExtracting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Default.CropFree, contentDescription = "Read text")
                        Spacer(Modifier.width(6.dp))
                        Text("Read text")
                    }
                }
            }
        }
    }
}
