package com.smartschool.attendance.core.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object CameraXUtils {

    suspend fun getCameraProvider(context: Context): ProcessCameraProvider =
        suspendCancellableCoroutine { cont ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                runCatching { future.get() }
                    .onSuccess { if (cont.isActive) cont.resume(it) }
                    .onFailure { if (cont.isActive) cont.resumeWithException(it) }
            }, ContextCompat.getMainExecutor(context))
        }

    fun hasCamera(provider: ProcessCameraProvider, selector: CameraSelector): Boolean =
        runCatching { provider.hasCamera(selector) }.getOrDefault(false)

    const val DEFAULT_MAX_DIMENSION = 1024

    fun imageProxyToRotatedBitmap(
        image: ImageProxy,
        mirrorHorizontally: Boolean = false,
        maxDimension: Int = DEFAULT_MAX_DIMENSION
    ): Bitmap {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees.toFloat()

        // Compute scale factor so neither width nor height exceeds maxDimension
        val longestSide = maxOf(raw.width, raw.height)
        val scale = if (longestSide > maxDimension) maxDimension.toFloat() / longestSide else 1f

        val needsTransform = rotation != 0f || mirrorHorizontally || scale < 1f
        if (!needsTransform) {
            return raw
        }

        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
            if (mirrorHorizontally) postScale(-1f, 1f)
        }
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed !== raw && !raw.isRecycled) {
            raw.recycle()
        }
        return transformed
    }

    fun downscaleIfNeeded(
        source: Bitmap,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        recycleSource: Boolean = false
    ): Bitmap {
        val longestSide = maxOf(source.width, source.height)
        if (longestSide <= maxDimension) {
            return source
        }
        val scale = maxDimension.toFloat() / longestSide
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (recycleSource && scaled !== source && !source.isRecycled) {
            source.recycle()
        }
        return scaled
    }
}
