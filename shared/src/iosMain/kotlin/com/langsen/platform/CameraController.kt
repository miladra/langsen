package com.langsen.platform

actual class CameraController {
    actual fun bindToLifecycle(lifecycleOwner: Any, surfaceProvider: Any) {
        throw NotImplementedError("Not implemented on iOS")
    }
    actual fun setDisplayRotation(degrees: Int) {}
    actual suspend fun capturePhoto(): ByteArray =
        throw NotImplementedError("Not implemented on iOS")
    actual fun unbind() {
        throw NotImplementedError("Not implemented on iOS")
    }
}
