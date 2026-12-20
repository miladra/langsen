package com.langsen.presentation.camera

import androidx.compose.ui.geometry.Offset

data class CameraState(
    val capturedImageBytes: ByteArray? = null,
    val userRotationDegrees: Int = 0,
    val cropStart: Offset? = null,
    val cropEnd: Offset? = null,
    val isExtracting: Boolean = false,
    val error: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CameraState) return false
        return capturedImageBytes.contentEquals(other.capturedImageBytes) &&
            userRotationDegrees == other.userRotationDegrees &&
            cropStart == other.cropStart && cropEnd == other.cropEnd &&
            isExtracting == other.isExtracting && error == other.error
    }
    override fun hashCode(): Int {
        var result = capturedImageBytes?.contentHashCode() ?: 0
        result = 31 * result + userRotationDegrees.hashCode()
        result = 31 * result + (cropStart?.hashCode() ?: 0)
        result = 31 * result + (cropEnd?.hashCode() ?: 0)
        result = 31 * result + isExtracting.hashCode()
        result = 31 * result + (error?.hashCode() ?: 0)
        return result
    }
}
