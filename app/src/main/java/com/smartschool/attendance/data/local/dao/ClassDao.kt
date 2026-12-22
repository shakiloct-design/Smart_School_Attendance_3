package com.smartschool.attendance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.smartschool.attendance.data.local.entity.ClassEntity
import kotlinx.coroutines.flow.Flow

data class ClassWithCountRow(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val isArchived: Boolean,
    val studentCount: Int
)

@Dao
interface ClassDao {

    @Query(
        """
        SELECT c.id, c.name, c.normalizedName, c.isArchived,
               COUNT(s.id) AS studentCount
        FROM classes c
        LEFT JOIN students s ON s.classId = c.id AND s.isActive = 1
        WHERE (:includeArchived = 1 OR c.isArchived = 0)
        GROUP BY c.id
        ORDER BY c.isArchived ASC, c.name COLLATE NOCASE ASC
        """
    )
    fun observeClasses(includeArchived: Boolean): Flow<List<ClassWithCountRow>>

    @Query("SELECT * FROM classes ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllClasses(): List<ClassEntity>

    @Query("SELECT * FROM classes WHERE id = :classId LIMIT 1")
    suspend fun getById(classId: Long): ClassEntity?

    @Query("SELECT * FROM classes WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): ClassEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ClassEntity): Long

    @Update
    suspend fun update(entity: ClassEntity)

    @Query("UPDATE classes SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :classId")
    suspend fun setArchived(classId: Long, archived: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun delete(entity: ClassEntity)

    @Query("DELETE FROM classes")
    suspend fun deleteAll()
}
