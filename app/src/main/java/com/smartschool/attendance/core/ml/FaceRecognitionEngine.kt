package com.smartschool.attendance.core.ml

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.smartschool.attendance.core.camera.CameraXUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface FaceDetectionOutcome {
    data class SingleFace(val faceCrop: Bitmap, val boundingBox: Rect) : FaceDetectionOutcome
    data object NoFaceDetected : FaceDetectionOutcome
    data class MultipleFaces(val count: Int) : FaceDetectionOutcome
    data class PoorPose(val reason: String) : FaceDetectionOutcome
    data class Error(val message: String) : FaceDetectionOutcome
}

data class EnrolledFaceTemplate(
    val studentId: Long,
    val embedding: FloatArray,
    val modelId: String?
)

data class FaceMatchResult(
    val studentId: Long,
    val score: Float
)

@Singleton
class FaceRecognitionEngine @Inject constructor(
    private val embedder: TFLiteFaceEmbedder
) {
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setMinFaceSize(0.20f)
            .build()
    )

    val activeModelId: String
        get() = embedder.modelId

    suspend fun detectSingleFace(bitmap: Bitmap): FaceDetectionOutcome = withContext(Dispatchers.IO) {
        if (bitmap.isRecycled) {
            return@withContext FaceDetectionOutcome.Error("Image is no longer available. Please retake photo.")
        }
        val workingBitmap = try {
            CameraXUtils.downscaleIfNeeded(bitmap, maxDimension = CameraXUtils.DEFAULT_MAX_DIMENSION)
        } catch (oom: OutOfMemoryError) {
            return@withContext FaceDetectionOutcome.Error("Not enough memory to process image. Please retake.")
        } catch (e: Exception) {
            return@withContext FaceDetectionOutcome.Error(e.localizedMessage ?: "Failed to prepare image for face detection.")
        }

        try {
            val image = InputImage.fromBitmap(workingBitmap, 0)
            suspendCancellableCoroutine<FaceDetectionOutcome> { cont ->
                detector.process(image)
                    .addOnSuccessListener { faces ->
                        if (!cont.isActive) return@addOnSuccessListener
                        val outcome = try {
                            evaluateFaces(workingBitmap, faces)
                        } catch (oom: OutOfMemoryError) {
                            FaceDetectionOutcome.Error("Out of memory while cropping face.")
                        } catch (e: Exception) {
                            FaceDetectionOutcome.Error(e.localizedMessage ?: "Face crop failed.")
                        }
                        cont.resume(outcome)
                    }
                    .addOnFailureListener { error ->
                        if (!cont.isActive) return@addOnFailureListener
                        cont.resume(FaceDetectionOutcome.Error(error.localizedMessage ?: "Face detector failed."))
                    }
            }
        } catch (oom: OutOfMemoryError) {
            FaceDetectionOutcome.Error("Out of memory while running face detector.")
        } catch (e: Exception) {
            FaceDetectionOutcome.Error(e.localizedMessage ?: "Face detection error.")
        } finally {
            if (workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
        }
    }

    private fun evaluateFaces(bitmap: Bitmap, faces: List<Face>): FaceDetectionOutcome {
        if (faces.isEmpty()) return FaceDetectionOutcome.NoFaceDetected
        if (faces.size > 1) return FaceDetectionOutcome.MultipleFaces(faces.size)

        val face = faces.first()
        if (kotlin.math.abs(face.headEulerAngleY) > 28f || kotlin.math.abs(face.headEulerAngleZ) > 25f) {
            return FaceDetectionOutcome.PoorPose("Please look straight at the camera.")
        }

        val box = face.boundingBox
        val padX = (box.width() * 0.12f).toInt()
        val padY = (box.height() * 0.16f).toInt()
        val left = (box.left - padX).coerceAtLeast(0)
        val top = (box.top - padY).coerceAtLeast(0)
        val right = (box.right + padX).coerceAtMost(bitmap.width)
        val bottom = (box.bottom + padY).coerceAtMost(bitmap.height)

        if (right - left < 32 || bottom - top < 32) {
            return FaceDetectionOutcome.NoFaceDetected
        }

        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        return FaceDetectionOutcome.SingleFace(crop, Rect(left, top, right, bottom))
    }

    fun extractEmbedding(faceCrop: Bitmap): FloatArray = embedder.embed(faceCrop)

    fun extractEmbeddingAndRecycle(faceCrop: Bitmap): FloatArray = try {
        embedder.embed(faceCrop)
    } finally {
        if (!faceCrop.isRecycled) {
            faceCrop.recycle()
        }
    }

    fun matchAgainstClassTemplates(
        queryEmbedding: FloatArray,
        templates: List<EnrolledFaceTemplate>
    ): FaceMatchResult? {
        if (templates.isEmpty()) return null
        var bestId = -1L
        var bestScore = -1f
        templates.forEach { template ->
            if (template.embedding.size == queryEmbedding.size &&
                (template.modelId == null || template.modelId == embedder.modelId)
            ) {
                val score = VectorMath.cosineSimilarity(queryEmbedding, template.embedding)
                if (score > bestScore) {
                    bestScore = score
                    bestId = template.studentId
                }
            }
        }
        return if (bestId != -1L && bestScore >= embedder.matchThreshold) {
            FaceMatchResult(bestId, bestScore)
        } else {
            null
        }
    }
}
