package com.smartschool.attendance.core.ml

import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional TensorFlow Lite MobileFaceNet embedder.
 * Automatically activates when `app/src/main/assets/mobilefacenet.tflite` is bundled.
 * Otherwise delegates transparently to [LandmarkGeometryEmbedder].
 */
@Singleton
class TFLiteFaceEmbedder @Inject constructor(
    @ApplicationContext private val context: Context
) : FaceEmbedder {

    private val fallback = LandmarkGeometryEmbedder()
    private val interpreter: Interpreter? by lazy { loadInterpreterIfPresent() }

    override val modelId: String
        get() = if (interpreter != null) "mobilefacenet-v1" else fallback.modelId

    override val matchThreshold: Float
        get() = if (interpreter != null) 0.72f else fallback.matchThreshold

    override fun embed(alignedFace: Bitmap): FloatArray {
        val tflite = interpreter ?: return fallback.embed(alignedFace)
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(alignedFace, INPUT_SIZE, INPUT_SIZE, true)
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            try {
                scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
            } finally {
                if (scaled !== alignedFace && !scaled.isRecycled) {
                    scaled.recycle()
                }
            }
            val inputBuffer = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3 * 4)
                .order(ByteOrder.nativeOrder())

            for (pixel in pixels) {
                val r = ((pixel shr 16) and 0xFF)
                val g = ((pixel shr 8) and 0xFF)
                val b = (pixel and 0xFF)
                inputBuffer.putFloat((r - 127.5f) / 128f)
                inputBuffer.putFloat((g - 127.5f) / 128f)
                inputBuffer.putFloat((b - 127.5f) / 128f)
            }
            inputBuffer.rewind()

            val output = Array(1) { FloatArray(EMBEDDING_DIM) }
            tflite.run(inputBuffer, output)
            VectorMath.l2Normalize(output[0])
        }.getOrElse { fallback.embed(alignedFace) }
    }

    private fun loadInterpreterIfPresent(): Interpreter? = runCatching {
        val assetFd = context.assets.openFd(MODEL_ASSET_NAME)
        val inputStream = FileInputStream(assetFd.fileDescriptor)
        val channel = inputStream.channel
        val mapped: MappedByteBuffer = channel.map(
            FileChannel.MapMode.READ_ONLY,
            assetFd.startOffset,
            assetFd.declaredLength
        )
        Interpreter(mapped, Interpreter.Options().apply { numThreads = 2 })
    }.getOrNull()

    companion object {
        private const val MODEL_ASSET_NAME = "mobilefacenet.tflite"
        private const val INPUT_SIZE = 112
        private const val EMBEDDING_DIM = 192
    }
}
