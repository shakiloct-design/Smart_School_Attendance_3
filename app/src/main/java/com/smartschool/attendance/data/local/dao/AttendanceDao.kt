package com.smartschool.attendance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartschool.attendance.data.local.entity.AttendanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

    @Query("SELECT * FROM attendance WHERE classId = :classId AND dateIso = :dateIso")
    fun observeForClassAndDate(classId: Long, dateIso: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE classId = :classId AND dateIso = :dateIso")
    suspend fun getForClassAndDate(classId: Long, dateIso: String): List<AttendanceEntity>

    @Query(
        """
        SELECT * FROM attendance
        WHERE classId = :classId AND dateIso LIKE :monthPrefix || '%'
        ORDER BY dateIso ASC
        """
    )
    suspend fun getForClassAndMonth(classId: Long, monthPrefix: String): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE studentId = :studentId ORDER BY dateIso DESC")
    suspend fun getHistoryForStudent(studentId: Long): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE studentId = :studentId AND dateIso = :dateIso LIMIT 1")
    suspend fun getForStudentAndDate(studentId: Long, dateIso: String): AttendanceEntity?

    @Query("SELECT * FROM attendance ORDER BY dateIso ASC")
    suspend fun getAllAttendance(): List<AttendanceEntity>

    /** Returns -1L if attendance for the same student and date already exists (duplicate guard). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AttendanceEntity>)

    @Query("DELETE FROM attendance")
    suspend fun deleteAll()
}
