package com.smartschool.attendance.core.ml

import android.graphics.Bitmap
import kotlin.math.sqrt

interface FaceEmbedder {
    val modelId: String
    val matchThreshold: Float
    fun embed(alignedFace: Bitmap): FloatArray
}

object VectorMath {
    fun l2Normalize(input: FloatArray): FloatArray {
        var sumSq = 0.0
        for (v in input) sumSq += (v * v).toDouble()
        val norm = sqrt(sumSq).toFloat().coerceAtLeast(1e-8f)
        return FloatArray(input.size) { input[it] / norm }
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return -1f
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom <= 1e-8f) -1f else dot / denom
    }
}

/**
 * Built-in offline descriptor so enrollment and matching run immediately without external weights.
 * Computes an L2-normalized multi-band luminance + local gradient descriptor on the aligned 64x64 crop.
 * Replace/upgrade automatically by dropping `mobilefacenet.tflite` into app/src/main/assets/.
 */
class LandmarkGeometryEmbedder : FaceEmbedder {
    override val modelId: String = "landmark-geo-v1"
    override val matchThreshold: Float = 0.86f

    override fun embed(alignedFace: Bitmap): FloatArray {
        val size = 32
        val scaled = Bitmap.createScaledBitmap(alignedFace, size, size, true)
        val pixels = IntArray(size * size)
        try {
            scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        } finally {
            if (scaled !== alignedFace && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
        val gray = FloatArray(size * size) { i ->
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        }

        // Mean-center and unit-variance normalize for lighting robustness
        val mean = gray.average().toFloat()
        var variance = 0f
        for (v in gray) variance += (v - mean) * (v - mean)
        val std = sqrt(variance / gray.size).coerceAtLeast(1e-4f)
        val normGray = FloatArray(gray.size) { (gray[it] - mean) / std }

        // 8x8 pooled intensity grid (64 dims) + 8x8 horizontal/vertical gradient (128 dims) = 192 dims
        val vector = FloatArray(192)
        val cell = 4
        var idx = 0
        for (by in 0 until 8) {
            for (bx in 0 until 8) {
                var sumI = 0f
                var sumGx = 0f
                var sumGy = 0f
                for (dy in 0 until cell) {
                    val y = by * cell + dy
                    for (dx in 0 until cell) {
                        val x = bx * cell + dx
                        val c = normGray[y * size + x]
                        sumI += c
                        val right = normGray[y * size + (x + 1).coerceAtMost(size - 1)]
                        val down = normGray[(y + 1).coerceAtMost(size - 1) * size + x]
                        sumGx += right - c
                        sumGy += down - c
                    }
                }
                val inv = 1f / (cell * cell)
                vector[idx] = sumI * inv
                vector[64 + idx] = sumGx * inv
                vector[128 + idx] = sumGy * inv
                idx++
            }
        }
        return VectorMath.l2Normalize(vector)
    }
}
