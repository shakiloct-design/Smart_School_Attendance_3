package com.smartschool.attendance.core.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypts sensitive student face photos, Aadhaar front/back images, and biometric
 * face templates at rest using AES-256-GCM backed by the hardware Android Keystore.
 *
 * Files are written inside private internal storage (filesDir/encrypted_media/)
 * with a .nomedia marker so gallery scanners never index them.
 */
@Singleton
class EncryptedMediaStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mediaDir: File by lazy {
        File(context.filesDir, MEDIA_DIR_NAME).apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) noMedia.createNewFile()
        }
    }

    private fun ensureMediaDir(): File {
        val dir = File(context.filesDir, MEDIA_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs() && !dir.exists()) {
            throw IllegalStateException("Unable to create private media directory.")
        }
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
        return dir
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Android Keystore enforces randomized encryption: let Keystore generate the IV automatically.
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv ?: error("Android Keystore failed to generate GCM IV.")
        require(iv.size == GCM_IV_LENGTH) { "Unexpected GCM IV length: ${iv.size}" }
        val cipherText = cipher.doFinal(plainBytes)
        return ByteArray(iv.size + cipherText.size).also { out ->
            System.arraycopy(iv, 0, out, 0, iv.size)
            System.arraycopy(cipherText, 0, out, iv.size, cipherText.size)
        }
    }

    fun decryptBytes(payload: ByteArray): ByteArray {
        require(payload.size > GCM_IV_LENGTH) { "Corrupted encrypted payload" }
        val iv = payload.copyOfRange(0, GCM_IV_LENGTH)
        val cipherText = payload.copyOfRange(GCM_IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun saveEncryptedBitmap(
        prefix: String,
        bitmap: Bitmap,
        quality: Int = 80,
        maxDimension: Int = MAX_IMAGE_DIMENSION
    ): String {
        require(!bitmap.isRecycled) { "Captured image is no longer available. Please retake." }
        val dir = ensureMediaDir()

        val longestSide = maxOf(bitmap.width, bitmap.height)
        val targetBitmap = if (longestSide > maxDimension) {
            val scale = maxDimension.toFloat() / longestSide
            val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }

        val jpegBytes = try {
            ByteArrayOutputStream().use { baos ->
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                baos.toByteArray()
            }
        } finally {
            if (targetBitmap !== bitmap && !targetBitmap.isRecycled) {
                targetBitmap.recycle()
            }
        }

        val encrypted = encryptBytes(jpegBytes)
        val filename = "${prefix}_${UUID.randomUUID()}.enc"
        File(dir, filename).writeBytes(encrypted)
        return filename
    }

    fun saveRawEncryptedFile(filename: String, plainBytes: ByteArray) {
        val dir = ensureMediaDir()
        val encrypted = encryptBytes(plainBytes)
        File(dir, filename).writeBytes(encrypted)
    }

    fun readDecryptedBytes(filename: String?): ByteArray? {
        if (filename.isNullOrBlank()) return null
        val file = File(mediaDir, filename)
        if (!file.exists()) return null
        return runCatching { decryptBytes(file.readBytes()) }.getOrNull()
    }

    fun loadDecryptedBitmap(filename: String?): Bitmap? {
        val bytes = readDecryptedBytes(filename) ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun encryptEmbedding(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4)
        vector.forEach { buffer.putFloat(it) }
        return encryptBytes(buffer.array())
    }

    fun decryptEmbedding(payload: ByteArray?): FloatArray? {
        if (payload == null) return null
        return runCatching {
            val raw = decryptBytes(payload)
            val buffer = ByteBuffer.wrap(raw)
            FloatArray(raw.size / 4) { buffer.getFloat() }
        }.getOrNull()
    }

    fun deleteFile(filename: String?) {
        if (filename.isNullOrBlank()) return
        val file = File(mediaDir, filename)
        if (file.exists()) {
            // Overwrite length with zeros before deleting for extra hygiene
            runCatching { file.writeBytes(ByteArray(0)) }
            file.delete()
        }
    }

    fun deleteAllAadhaarFiles() {
        mediaDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("aadhaar_")) {
                runCatching { file.writeBytes(ByteArray(0)) }
                file.delete()
            }
        }
    }

    fun deleteAllMedia() {
        mediaDir.listFiles()?.forEach { file ->
            if (file.name != ".nomedia") {
                runCatching { file.writeBytes(ByteArray(0)) }
                file.delete()
            }
        }
    }

    fun listAllMediaFiles(): List<File> =
        mediaDir.listFiles()?.filter { it.isFile && it.name != ".nomedia" }.orEmpty()

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "smart_school_media_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        const val MAX_IMAGE_DIMENSION = 1024
        const val MEDIA_DIR_NAME = "encrypted_media"
    }
}
