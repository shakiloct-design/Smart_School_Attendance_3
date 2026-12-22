package com.smartschool.attendance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.smartschool.attendance.data.local.entity.StudentEntity
import kotlinx.coroutines.flow.Flow

data class StudentSearchRow(
    val id: Long,
    val classId: Long,
    val className: String,
    val name: String,
    val designation: String,
    val photoPath: String?,
    val aadhaarFrontPath: String?,
    val aadhaarBackPath: String?,
    val hasFaceTemplate: Boolean,
    val embeddingModelId: String?
)

@Dao
interface StudentDao {

    @Query("SELECT * FROM students WHERE classId = :classId AND isActive = 1 ORDER BY id ASC")
    fun observeStudentsByClass(classId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE classId = :classId AND isActive = 1 ORDER BY id ASC")
    suspend fun getStudentsByClass(classId: Long): List<StudentEntity>

    @Query("SELECT * FROM students ORDER BY classId ASC, id ASC")
    suspend fun getAllStudents(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getById(studentId: Long): StudentEntity?

    @Query("SELECT * FROM students WHERE classId = :classId AND normalizedName = :normalizedName LIMIT 1")
    suspend fun findDuplicate(classId: Long, normalizedName: String): StudentEntity?

    @Query(
        """
        SELECT s.id, s.classId, c.name AS className, s.name, s.designation,
               s.photoPath, s.aadhaarFrontPath, s.aadhaarBackPath,
               CASE WHEN s.faceEmbeddingEncrypted IS NOT NULL THEN 1 ELSE 0 END AS hasFaceTemplate,
               s.embeddingModelId
        FROM students s
        INNER JOIN classes c ON c.id = s.classId
        WHERE s.isActive = 1 AND s.name LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY c.name COLLATE NOCASE ASC, s.name COLLATE NOCASE ASC
        """
    )
    fun searchByName(query: String): Flow<List<StudentSearchRow>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: StudentEntity): Long

    @Update
    suspend fun update(entity: StudentEntity)

    @Query("UPDATE students SET aadhaarFrontPath = NULL, aadhaarBackPath = NULL WHERE id = :studentId")
    suspend fun clearAadhaarPaths(studentId: Long)

    @Query("UPDATE students SET aadhaarFrontPath = NULL, aadhaarBackPath = NULL")
    suspend fun clearAllAadhaarPaths()

    @Delete
    suspend fun delete(entity: StudentEntity)

    @Query("DELETE FROM students")
    suspend fun deleteAll()
}
