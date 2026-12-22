package com.smartschool.attendance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["classId", "normalizedName"], unique = true),
        Index(value = ["classId"]),
        Index(value = ["name"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val name: String,
    val normalizedName: String,
    val designation: String,
    val photoPath: String? = null,
    val aadhaarFrontPath: String? = null,
    val aadhaarBackPath: String? = null,
    val faceEmbeddingEncrypted: ByteArray? = null,
    val embeddingModelId: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StudentEntity) return false
        return id == other.id &&
            classId == other.classId &&
            name == other.name &&
            designation == other.designation &&
            photoPath == other.photoPath &&
            aadhaarFrontPath == other.aadhaarFrontPath &&
            aadhaarBackPath == other.aadhaarBackPath &&
            faceEmbeddingEncrypted.contentEquals(other.faceEmbeddingEncrypted) &&
            embeddingModelId == other.embeddingModelId &&
            isActive == other.isActive
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + classId.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + designation.hashCode()
        result = 31 * result + (faceEmbeddingEncrypted?.contentHashCode() ?: 0)
        return result
    }
}
