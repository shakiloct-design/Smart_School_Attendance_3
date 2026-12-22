package com.smartschool.attendance.data.repository

import android.graphics.Bitmap
import androidx.room.withTransaction
import com.smartschool.attendance.core.ml.EnrolledFaceTemplate
import com.smartschool.attendance.core.security.EncryptedMediaStore
import com.smartschool.attendance.core.util.AttendanceCalculator
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.data.local.AttendanceDatabase
import com.smartschool.attendance.data.local.entity.AttendanceEntity
import com.smartschool.attendance.data.local.entity.ClassEntity
import com.smartschool.attendance.data.local.entity.FeeDepositEntity
import com.smartschool.attendance.data.local.entity.StudentEntity
import com.smartschool.attendance.domain.model.AttendanceDraftRow
import com.smartschool.attendance.domain.model.AttendanceSource
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.domain.model.Designation
import com.smartschool.attendance.domain.model.MonthlyClassReport
import com.smartschool.attendance.domain.model.MonthlyStudentReportRow
import com.smartschool.attendance.domain.model.SaveResult
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.model.Student
import com.smartschool.attendance.domain.model.StudentHistoryEntry
import com.smartschool.attendance.domain.repository.AttendanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttendanceRepositoryImpl @Inject constructor(
    private val database: AttendanceDatabase,
    private val mediaStore: EncryptedMediaStore
) : AttendanceRepository {

    override fun observeClasses(includeArchived: Boolean): Flow<List<SchoolClass>> =
        database.classDao().observeClasses(includeArchived).map { rows ->
            rows.map { SchoolClass(it.id, it.name, it.isArchived, it.studentCount) }
        }

    override suspend fun createClass(name: String): SaveResult<Long> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext SaveResult.Error("Please enter a class name.")
        val normalized = trimmed.lowercase()
        if (database.classDao().getByNormalizedName(normalized) != null) {
            return@withContext SaveResult.Error("A class with this name already exists.")
        }
        val id = database.classDao().insert(ClassEntity(name = trimmed, normalizedName = normalized))
        SaveResult.Success(id)
    }

    override suspend fun renameClass(classId: Long, newName: String): SaveResult<Unit> = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext SaveResult.Error("Please enter a class name.")
        val existing = database.classDao().getById(classId)
            ?: return@withContext SaveResult.Error("Class not found.")
        val normalized = trimmed.lowercase()
        val conflict = database.classDao().getByNormalizedName(normalized)
        if (conflict != null && conflict.id != classId) {
            return@withContext SaveResult.Error("A class with this name already exists.")
        }
        database.classDao().update(
            existing.copy(name = trimmed, normalizedName = normalized, updatedAt = System.currentTimeMillis())
        )
        SaveResult.Success(Unit)
    }

    override suspend fun setClassArchived(classId: Long, archived: Boolean) = withContext(Dispatchers.IO) {
        database.classDao().setArchived(classId, archived)
    }

    override suspend fun deleteClass(classId: Long) = withContext(Dispatchers.IO) {
        val classEntity = database.classDao().getById(classId) ?: return@withContext
        val students = database.studentDao().getStudentsByClass(classId)
        students.forEach { s ->
            mediaStore.deleteFile(s.photoPath)
            mediaStore.deleteFile(s.aadhaarFrontPath)
            mediaStore.deleteFile(s.aadhaarBackPath)
        }
        database.classDao().delete(classEntity)
    }

    override fun observeStudentsByClass(classId: Long): Flow<List<Student>> =
        database.studentDao().observeStudentsByClass(classId).map { list -> list.map { it.toDomain() } }

    override fun searchStudents(query: String): Flow<List<Student>> =
        database.studentDao().searchByName(query.trim()).map { rows ->
            rows.map { r ->
                Student(
                    id = r.id,
                    classId = r.classId,
                    className = r.className,
                    name = r.name,
                    designation = Designation.fromNameOrCode(r.designation),
                    photoPath = r.photoPath,
                    aadhaarFrontPath = r.aadhaarFrontPath,
                    aadhaarBackPath = r.aadhaarBackPath,
                    hasFaceTemplate = r.hasFaceTemplate,
                    embeddingModelId = r.embeddingModelId
                )
            }
        }

    override suspend fun getStudentById(studentId: Long): Student? = withContext(Dispatchers.IO) {
        database.studentDao().getById(studentId)?.toDomain()
    }

    override suspend fun enrollStudent(
        classId: Long,
        name: String,
        designation: Designation,
        studentPhoto: Bitmap?,
        aadhaarFront: Bitmap?,
        aadhaarBack: Bitmap?,
        faceEmbedding: FloatArray?,
        modelId: String?
    ): SaveResult<Long> = withContext(Dispatchers.IO) {
        var photoPath: String? = null
        var frontPath: String? = null
        var backPath: String? = null

        try {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext SaveResult.Error("Student name is required.")
            if (database.classDao().getById(classId) == null) {
                return@withContext SaveResult.Error("Please select a valid class.")
            }
            val normalized = trimmed.lowercase()
            if (database.studentDao().findDuplicate(classId, normalized) != null) {
                return@withContext SaveResult.Error("A student with this name already exists in this class.")
            }

            // Compress (max 1024px, JPEG 80%), encrypt, and store inside context.filesDir/encrypted_media/.
            // Only filename path strings are persisted in Room/SQLite — never raw image bytes or Bitmaps.
            photoPath = studentPhoto?.takeUnless { it.isRecycled }?.let {
                mediaStore.saveEncryptedBitmap("photo", it, quality = 80, maxDimension = EncryptedMediaStore.MAX_IMAGE_DIMENSION)
            }
            frontPath = aadhaarFront?.takeUnless { it.isRecycled }?.let {
                mediaStore.saveEncryptedBitmap("aadhaar_front", it, quality = 80, maxDimension = EncryptedMediaStore.MAX_IMAGE_DIMENSION)
            }
            backPath = aadhaarBack?.takeUnless { it.isRecycled }?.let {
                mediaStore.saveEncryptedBitmap("aadhaar_back", it, quality = 80, maxDimension = EncryptedMediaStore.MAX_IMAGE_DIMENSION)
            }
            val encryptedEmbedding = faceEmbedding?.let { mediaStore.encryptEmbedding(it) }

            val id = database.studentDao().insert(
                StudentEntity(
                    classId = classId,
                    name = trimmed.uppercase(),
                    normalizedName = normalized,
                    designation = designation.name,
                    photoPath = photoPath,
                    aadhaarFrontPath = frontPath,
                    aadhaarBackPath = backPath,
                    faceEmbeddingEncrypted = encryptedEmbedding,
                    embeddingModelId = modelId
                )
            )
            SaveResult.Success(id)
        } catch (oom: OutOfMemoryError) {
            mediaStore.deleteFile(photoPath)
            mediaStore.deleteFile(frontPath)
            mediaStore.deleteFile(backPath)
            SaveResult.Error("Not enough memory to save photos. Please retake and try again.")
        } catch (e: Exception) {
            mediaStore.deleteFile(photoPath)
            mediaStore.deleteFile(frontPath)
            mediaStore.deleteFile(backPath)
            SaveResult.Error(e.localizedMessage ?: "Failed to save student record. Please try again.")
        }
    }

    override suspend fun deleteStudentAadhaarImages(studentId: Long) = withContext(Dispatchers.IO) {
        val entity = database.studentDao().getById(studentId) ?: return@withContext
        mediaStore.deleteFile(entity.aadhaarFrontPath)
        mediaStore.deleteFile(entity.aadhaarBackPath)
        database.studentDao().clearAadhaarPaths(studentId)
    }

    override suspend fun deleteStudent(studentId: Long) = withContext(Dispatchers.IO) {
        val entity = database.studentDao().getById(studentId) ?: return@withContext
        mediaStore.deleteFile(entity.photoPath)
        mediaStore.deleteFile(entity.aadhaarFrontPath)
        mediaStore.deleteFile(entity.aadhaarBackPath)
        database.studentDao().delete(entity)
    }

    override suspend fun getClassFaceTemplates(classId: Long): List<EnrolledFaceTemplate> =
        withContext(Dispatchers.IO) {
            database.studentDao().getStudentsByClass(classId).mapNotNull { entity ->
                val vec = mediaStore.decryptEmbedding(entity.faceEmbeddingEncrypted) ?: return@mapNotNull null
                EnrolledFaceTemplate(entity.id, vec, entity.embeddingModelId)
            }
        }

    override suspend fun loadDecryptedBitmap(filename: String?): Bitmap? =
        withContext(Dispatchers.IO) { mediaStore.loadDecryptedBitmap(filename) }

    override suspend fun loadAttendanceDraft(classId: Long, date: LocalDate): List<AttendanceDraftRow> =
        withContext(Dispatchers.IO) {
            val dateIso = CalendarUtils.toIsoDate(date)
            val students = database.studentDao().getStudentsByClass(classId)
            val existingAttendance = database.attendanceDao().getForClassAndDate(classId, dateIso)
                .associateBy { it.studentId }
            val existingFees = database.feeDepositDao().getForClassAndDate(classId, dateIso)
                .associateBy { it.studentId }

            students.map { entity ->
                val att = existingAttendance[entity.id]
                val fee = existingFees[entity.id]
                AttendanceDraftRow(
                    student = entity.toDomain(),
                    status = att?.let { AttendanceStatus.fromCode(it.status) },
                    feeAmountText = fee?.amountInr?.takeIf { it > 0 }?.toString().orEmpty(),
                    source = att?.source?.let {
                        runCatching { AttendanceSource.valueOf(it) }.getOrDefault(AttendanceSource.MANUAL)
                    } ?: AttendanceSource.MANUAL,
                    alreadySaved = att != null
                )
            }
        }

    override suspend fun markSingleAttendanceIfAbsent(
        studentId: Long,
        classId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        source: AttendanceSource,
        confidenceScore: Float?
    ): Boolean = withContext(Dispatchers.IO) {
        val insertedId = database.attendanceDao().insertIfAbsent(
            AttendanceEntity(
                studentId = studentId,
                classId = classId,
                dateIso = CalendarUtils.toIsoDate(date),
                status = status.code,
                source = source.name,
                confidenceScore = confidenceScore
            )
        )
        insertedId != -1L
    }

    override suspend fun saveAttendanceDraft(
        classId: Long,
        date: LocalDate,
        rows: List<AttendanceDraftRow>
    ) = withContext(Dispatchers.IO) {
        val dateIso = CalendarUtils.toIsoDate(date)
        val monthKey = CalendarUtils.toMonthKey(YearMonth.from(date))
        val now = System.currentTimeMillis()

        database.withTransaction {
            val attEntities = rows.mapNotNull { row ->
                val st = row.status ?: return@mapNotNull null
                AttendanceEntity(
                    studentId = row.student.id,
                    classId = classId,
                    dateIso = dateIso,
                    status = st.code,
                    source = row.source.name,
                    updatedAt = now
                )
            }
            if (attEntities.isNotEmpty()) {
                database.attendanceDao().upsertAll(attEntities)
            }

            val feeEntities = mutableListOf<FeeDepositEntity>()
            rows.forEach { row ->
                val parsed = AttendanceCalculator.parseFeeAmountOrNull(row.feeAmountText) ?: 0
                if (parsed > 0) {
                    feeEntities += FeeDepositEntity(
                        studentId = row.student.id,
                        classId = classId,
                        dateIso = dateIso,
                        monthKey = monthKey,
                        amountInr = parsed,
                        updatedAt = now
                    )
                } else {
                    database.feeDepositDao().deleteForStudentAndDate(row.student.id, dateIso)
                }
            }
            if (feeEntities.isNotEmpty()) {
                database.feeDepositDao().upsertAll(feeEntities)
            }
        }
    }

    override suspend fun buildMonthlyReport(
        classId: Long,
        yearMonth: YearMonth,
        countHalfAsHalfPresent: Boolean
    ): MonthlyClassReport? = withContext(Dispatchers.IO) {
        val classEntity = database.classDao().getById(classId) ?: return@withContext null
        val monthKey = CalendarUtils.toMonthKey(yearMonth)
        val students = database.studentDao().getStudentsByClass(classId)
        val attendanceByStudent = database.attendanceDao()
            .getForClassAndMonth(classId, monthKey)
            .groupBy { it.studentId }
        val feesByStudent = database.feeDepositDao()
            .getMonthlyTotalsByClass(classId, monthKey)
            .associate { it.studentId to it.totalAmountInr }

        val rows = students.mapIndexed { idx, entity ->
            val dailyMap = mutableMapOf<Int, AttendanceStatus>()
            attendanceByStudent[entity.id].orEmpty().forEach { rec ->
                val day = CalendarUtils.parseIsoDate(rec.dateIso).dayOfMonth
                AttendanceStatus.fromCode(rec.status)?.let { dailyMap[day] = it }
            }
            val totalPresent = AttendanceCalculator.calculateTotalPresent(
                dailyMap.values,
                countHalfAsHalfPresent
            )
            MonthlyStudentReportRow(
                serialNumber = idx + 1,
                student = entity.toDomain(classEntity.name),
                dailyStatuses = dailyMap,
                totalPresent = totalPresent,
                totalFeeDepositInr = feesByStudent[entity.id] ?: 0
            )
        }

        MonthlyClassReport(
            schoolClass = SchoolClass(classEntity.id, classEntity.name, classEntity.isArchived, students.size),
            yearMonth = yearMonth,
            daysInMonth = CalendarUtils.daysInMonth(yearMonth),
            sundayDays = CalendarUtils.sundayDaysInMonth(yearMonth),
            rows = rows,
            grandTotalPresent = rows.sumOf { it.totalPresent },
            grandTotalFeeDepositInr = rows.sumOf { it.totalFeeDepositInr },
            countHalfAsHalfPresent = countHalfAsHalfPresent
        )
    }

    override suspend fun getStudentHistory(studentId: Long): List<StudentHistoryEntry> =
        withContext(Dispatchers.IO) {
            val attendance = database.attendanceDao().getHistoryForStudent(studentId)
            val feesByDate = database.feeDepositDao().getForStudent(studentId)
                .associate { it.dateIso to it.amountInr }
            attendance.mapNotNull { rec ->
                val status = AttendanceStatus.fromCode(rec.status) ?: return@mapNotNull null
                val source = runCatching { AttendanceSource.valueOf(rec.source) }
                    .getOrDefault(AttendanceSource.MANUAL)
                StudentHistoryEntry(
                    date = CalendarUtils.parseIsoDate(rec.dateIso),
                    status = status,
                    feeDepositInr = feesByDate[rec.dateIso] ?: 0,
                    source = source
                )
            }
        }

    override suspend fun deleteAllAadhaarImages() = withContext(Dispatchers.IO) {
        mediaStore.deleteAllAadhaarFiles()
        database.studentDao().clearAllAadhaarPaths()
    }

    override suspend fun wipeAllLocalData() = withContext(Dispatchers.IO) {
        mediaStore.deleteAllMedia()
        database.withTransaction {
            database.feeDepositDao().deleteAll()
            database.attendanceDao().deleteAll()
            database.studentDao().deleteAll()
            database.classDao().deleteAll()
        }
    }

    private fun StudentEntity.toDomain(className: String = ""): Student = Student(
        id = id,
        classId = classId,
        className = className,
        name = name,
        designation = Designation.fromNameOrCode(designation),
        photoPath = photoPath,
        aadhaarFrontPath = aadhaarFrontPath,
        aadhaarBackPath = aadhaarBackPath,
        hasFaceTemplate = faceEmbeddingEncrypted != null,
        embeddingModelId = embeddingModelId
    )
}
