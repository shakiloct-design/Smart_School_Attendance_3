package com.smartschool.attendance.core.security

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import com.smartschool.attendance.data.local.AttendanceDatabase
import com.smartschool.attendance.data.local.entity.AttendanceEntity
import com.smartschool.attendance.data.local.entity.ClassEntity
import com.smartschool.attendance.data.local.entity.FeeDepositEntity
import com.smartschool.attendance.data.local.entity.StudentEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val classes: List<ClassBackupDto>,
    val students: List<StudentBackupDto>,
    val attendance: List<AttendanceBackupDto>,
    val fees: List<FeeBackupDto>
)

@Serializable
data class ClassBackupDto(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class StudentBackupDto(
    val id: Long,
    val classId: Long,
    val name: String,
    val normalizedName: String,
    val designation: String,
    val photoPath: String?,
    val aadhaarFrontPath: String?,
    val aadhaarBackPath: String?,
    val faceEmbeddingBase64: String?,
    val embeddingModelId: String?,
    val isActive: Boolean,
    val createdAt: Long
)

@Serializable
data class AttendanceBackupDto(
    val id: Long,
    val studentId: Long,
    val classId: Long,
    val dateIso: String,
    val status: String,
    val source: String,
    val confidenceScore: Float?,
    val updatedAt: Long
)

@Serializable
data class FeeBackupDto(
    val id: Long,
    val studentId: Long,
    val classId: Long,
    val dateIso: String,
    val monthKey: String,
    val amountInr: Int,
    val updatedAt: Long
)

/**
 * Exports and restores a password-protected AES-256-GCM encrypted backup file (.ssa-backup).
 * Key derivation uses PBKDF2WithHmacSHA256 (120,000 iterations, random 16-byte salt).
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AttendanceDatabase,
    private val mediaStore: EncryptedMediaStore
) {
    private val json = Json { prettyPrint = false; ignoreUnknownKeys = true }

    suspend fun exportEncryptedBackup(destinationUri: Uri, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password.length >= 6) { "Use a backup password of at least 6 characters." }

                val payload = BackupPayload(
                    exportedAt = System.currentTimeMillis(),
                    classes = database.classDao().getAllClasses().map {
                        ClassBackupDto(it.id, it.name, it.normalizedName, it.isArchived, it.createdAt, it.updatedAt)
                    },
                    students = database.studentDao().getAllStudents().map { s ->
                        val plainEmbedding = mediaStore.decryptEmbedding(s.faceEmbeddingEncrypted)
                        val embBytes = plainEmbedding?.let { vec ->
                            java.nio.ByteBuffer.allocate(vec.size * 4).apply {
                                vec.forEach { putFloat(it) }
                            }.array()
                        }
                        StudentBackupDto(
                            id = s.id,
                            classId = s.classId,
                            name = s.name,
                            normalizedName = s.normalizedName,
                            designation = s.designation,
                            photoPath = s.photoPath,
                            aadhaarFrontPath = s.aadhaarFrontPath,
                            aadhaarBackPath = s.aadhaarBackPath,
                            faceEmbeddingBase64 = embBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) },
                            embeddingModelId = s.embeddingModelId,
                            isActive = s.isActive,
                            createdAt = s.createdAt
                        )
                    },
                    attendance = database.attendanceDao().getAllAttendance().map {
                        AttendanceBackupDto(it.id, it.studentId, it.classId, it.dateIso, it.status, it.source, it.confidenceScore, it.updatedAt)
                    },
                    fees = database.feeDepositDao().getAllFees().map {
                        FeeBackupDto(it.id, it.studentId, it.classId, it.dateIso, it.monthKey, it.amountInr, it.updatedAt)
                    }
                )

                val zipOutStream = ByteArrayOutputStream()
                ZipOutputStream(zipOutStream).use { zip ->
                    zip.putNextEntry(ZipEntry("database.json"))
                    zip.write(json.encodeToString(payload).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    mediaStore.listAllMediaFiles().forEach { file ->
                        val decrypted = mediaStore.readDecryptedBytes(file.name) ?: return@forEach
                        zip.putNextEntry(ZipEntry("media/${file.name}"))
                        zip.write(decrypted)
                        zip.closeEntry()
                    }
                }

                val encrypted = encryptWithPassword(zipOutStream.toByteArray(), password)
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    out.write(MAGIC_HEADER)
                    out.write(encrypted)
                } ?: error("Unable to open backup destination.")
            }
        }

    suspend fun restoreEncryptedBackup(sourceUri: Uri, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password.isNotBlank()) { "Enter the backup password." }
                val raw = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                    ?: error("Unable to read backup file.")

                require(raw.size > MAGIC_HEADER.size + SALT_LENGTH + IV_LENGTH) {
                    "Invalid backup file."
                }
                val header = raw.copyOfRange(0, MAGIC_HEADER.size)
                require(header.contentEquals(MAGIC_HEADER)) { "Not a valid Smart School backup file." }

                val encryptedPayload = raw.copyOfRange(MAGIC_HEADER.size, raw.size)
                val zipBytes = decryptWithPassword(encryptedPayload, password)

                var dbJson: String? = null
                val mediaFiles = mutableMapOf<String, ByteArray>()

                ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val content = zis.readBytes()
                        when {
                            entry.name == "database.json" -> dbJson = content.toString(Charsets.UTF_8)
                            entry.name.startsWith("media/") -> {
                                val fileName = entry.name.removePrefix("media/")
                                if (fileName.isNotBlank() && !fileName.contains("..")) {
                                    mediaFiles[fileName] = content
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                val payload = json.decodeFromString<BackupPayload>(
                    dbJson ?: error("Backup archive is missing database.json.")
                )

                mediaStore.deleteAllMedia()
                mediaFiles.forEach { (fileName, bytes) ->
                    mediaStore.saveRawEncryptedFile(fileName, bytes)
                }

                database.withTransaction {
                    database.feeDepositDao().deleteAll()
                    database.attendanceDao().deleteAll()
                    database.studentDao().deleteAll()
                    database.classDao().deleteAll()

                    payload.classes.forEach { c ->
                        database.classDao().insert(
                            ClassEntity(c.id, c.name, c.normalizedName, c.isArchived, c.createdAt, c.updatedAt)
                        )
                    }
                    payload.students.forEach { s ->
                        val encryptedEmbedding = s.faceEmbeddingBase64?.let { b64 ->
                            val rawEmb = Base64.decode(b64, Base64.NO_WRAP)
                            mediaStore.encryptBytes(rawEmb)
                        }
                        database.studentDao().insert(
                            StudentEntity(
                                id = s.id,
                                classId = s.classId,
                                name = s.name,
                                normalizedName = s.normalizedName,
                                designation = s.designation,
                                photoPath = s.photoPath,
                                aadhaarFrontPath = s.aadhaarFrontPath,
                                aadhaarBackPath = s.aadhaarBackPath,
                                faceEmbeddingEncrypted = encryptedEmbedding,
                                embeddingModelId = s.embeddingModelId,
                                isActive = s.isActive,
                                createdAt = s.createdAt
                            )
                        )
                    }
                    database.attendanceDao().upsertAll(
                        payload.attendance.map {
                            AttendanceEntity(it.id, it.studentId, it.classId, it.dateIso, it.status, it.source, it.confidenceScore, it.updatedAt)
                        }
                    )
                    database.feeDepositDao().upsertAll(
                        payload.fees.map {
                            FeeDepositEntity(it.id, it.studentId, it.classId, it.dateIso, it.monthKey, it.amountInr, it.updatedAt)
                        }
                    )
                }
            }
        }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun encryptWithPassword(plain: ByteArray, password: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LENGTH).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH).also { rng.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        val cipherText = cipher.doFinal(plain)
        return salt + iv + cipherText
    }

    private fun decryptWithPassword(payload: ByteArray, password: String): ByteArray {
        val salt = payload.copyOfRange(0, SALT_LENGTH)
        val iv = payload.copyOfRange(SALT_LENGTH, SALT_LENGTH + IV_LENGTH)
        val cipherText = payload.copyOfRange(SALT_LENGTH + IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText)
    }

    companion object {
        private val MAGIC_HEADER = "SSABKP1\u0000".toByteArray(Charsets.US_ASCII)
        private const val SALT_LENGTH = 16
        private const val IV_LENGTH = 12
        private const val PBKDF2_ITERATIONS = 120_000
    }
}
