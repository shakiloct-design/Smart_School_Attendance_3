package com.smartschool.attendance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartschool.attendance.data.local.entity.FeeDepositEntity

data class StudentFeeTotalRow(
    val studentId: Long,
    val totalAmountInr: Int
)

@Dao
interface FeeDepositDao {

    @Query("SELECT * FROM fee_deposits WHERE classId = :classId AND dateIso = :dateIso")
    suspend fun getForClassAndDate(classId: Long, dateIso: String): List<FeeDepositEntity>

    @Query(
        """
        SELECT studentId, COALESCE(SUM(amountInr), 0) AS totalAmountInr
        FROM fee_deposits
        WHERE classId = :classId AND monthKey = :monthKey
        GROUP BY studentId
        """
    )
    suspend fun getMonthlyTotalsByClass(classId: Long, monthKey: String): List<StudentFeeTotalRow>

    @Query("SELECT * FROM fee_deposits WHERE studentId = :studentId ORDER BY dateIso DESC")
    suspend fun getForStudent(studentId: Long): List<FeeDepositEntity>

    @Query("SELECT * FROM fee_deposits ORDER BY dateIso ASC")
    suspend fun getAllFees(): List<FeeDepositEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FeeDepositEntity>)

    @Query("DELETE FROM fee_deposits WHERE studentId = :studentId AND dateIso = :dateIso")
    suspend fun deleteForStudentAndDate(studentId: Long, dateIso: String)

    @Query("DELETE FROM fee_deposits")
    suspend fun deleteAll()
}
