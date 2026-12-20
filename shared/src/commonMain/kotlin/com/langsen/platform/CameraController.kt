package com.langsen.platform

expect class CameraController() {
    fun bindToLifecycle(lifecycleOwner: Any, surfaceProvider: Any)
    fun setDisplayRotation(degrees: Int)
    suspend fun capturePhoto(): ByteArray
    fun unbind()
}
