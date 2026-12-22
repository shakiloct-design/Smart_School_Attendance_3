package com.smartschool.attendance.domain.repository

import android.graphics.Bitmap
import com.smartschool.attendance.core.ml.EnrolledFaceTemplate
import com.smartschool.attendance.domain.model.AttendanceDraftRow
import com.smartschool.attendance.domain.model.AttendanceSource
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.domain.model.Designation
import com.smartschool.attendance.domain.model.MonthlyClassReport
import com.smartschool.attendance.domain.model.SaveResult
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.model.Student
import com.smartschool.attendance.domain.model.StudentHistoryEntry
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

interface AttendanceRepository {
    fun observeClasses(includeArchived: Boolean): Flow<List<SchoolClass>>
    suspend fun createClass(name: String): SaveResult<Long>
    suspend fun renameClass(classId: Long, newName: String): SaveResult<Unit>
    suspend fun setClassArchived(classId: Long, archived: Boolean)
    suspend fun deleteClass(classId: Long)

    fun observeStudentsByClass(classId: Long): Flow<List<Student>>
    fun searchStudents(query: String): Flow<List<Student>>
    suspend fun getStudentById(studentId: Long): Student?
    suspend fun enrollStudent(
        classId: Long,
        name: String,
        designation: Designation,
        studentPhoto: Bitmap?,
        aadhaarFront: Bitmap?,
        aadhaarBack: Bitmap?,
        faceEmbedding: FloatArray?,
        modelId: String?
    ): SaveResult<Long>
    suspend fun deleteStudentAadhaarImages(studentId: Long)
    suspend fun deleteStudent(studentId: Long)
    suspend fun getClassFaceTemplates(classId: Long): List<EnrolledFaceTemplate>
    suspend fun loadDecryptedBitmap(filename: String?): Bitmap?

    suspend fun loadAttendanceDraft(classId: Long, date: LocalDate): List<AttendanceDraftRow>
    suspend fun markSingleAttendanceIfAbsent(
        studentId: Long,
        classId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        source: AttendanceSource,
        confidenceScore: Float?
    ): Boolean
    suspend fun saveAttendanceDraft(
        classId: Long,
        date: LocalDate,
        rows: List<AttendanceDraftRow>
    )

    suspend fun buildMonthlyReport(
        classId: Long,
        yearMonth: YearMonth,
        countHalfAsHalfPresent: Boolean
    ): MonthlyClassReport?

    suspend fun getStudentHistory(studentId: Long): List<StudentHistoryEntry>

    suspend fun deleteAllAadhaarImages()
    suspend fun wipeAllLocalData()
}
