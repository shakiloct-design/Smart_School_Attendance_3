package com.smartschool.attendance.ui.screens.attendance

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.core.ml.EnrolledFaceTemplate
import com.smartschool.attendance.core.ml.FaceDetectionOutcome
import com.smartschool.attendance.core.ml.FaceRecognitionEngine
import com.smartschool.attendance.core.util.AttendanceCalculator
import com.smartschool.attendance.domain.model.AttendanceDraftRow
import com.smartschool.attendance.domain.model.AttendanceSource
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.model.Student
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MarkAttendanceUiState(
    val selectedClass: SchoolClass? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val rows: List<AttendanceDraftRow> = emptyList(),
    val isLoading: Boolean = false,
    val feedbackMessage: String? = null
)

data class FaceMatchBanner(
    val student: Student,
    val photo: Bitmap?,
    val alreadyMarked: Boolean,
    val score: Float
)

data class FaceScanUiState(
    val guidance: String = "Center one student face in the frame.",
    val lastMatch: FaceMatchBanner? = null,
    val students: List<Student> = emptyList(),
    val manualFallbackVisible: Boolean = false,
    val templatesLoaded: Int = 0
)

@HiltViewModel
class MarkAttendanceViewModel @Inject constructor(
    private val repository: AttendanceRepository,
    private val faceEngine: FaceRecognitionEngine
) : ViewModel() {

    val activeClasses: StateFlow<List<SchoolClass>> = repository.observeClasses(includeArchived = false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(MarkAttendanceUiState())
    val uiState: StateFlow<MarkAttendanceUiState> = _uiState

    private val _scanState = MutableStateFlow(FaceScanUiState())
    val scanState: StateFlow<FaceScanUiState> = _scanState

    private var cachedTemplates: List<EnrolledFaceTemplate> = emptyList()
    private var cachedStudentsById: Map<Long, Student> = emptyMap()
    private var consecutiveMisses = 0
    private var lastFrameHandledMs = 0L

    fun selectClass(schoolClass: SchoolClass) {
        _uiState.update { it.copy(selectedClass = schoolClass, feedbackMessage = null) }
        reloadDraft()
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date, feedbackMessage = null) }
        reloadDraft()
    }

    fun reloadDraft() {
        val cls = _uiState.value.selectedClass ?: return
        val date = _uiState.value.selectedDate
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val draft = repository.loadAttendanceDraft(cls.id, date)
            _uiState.update { it.copy(rows = draft, isLoading = false) }
        }
    }

    fun updateStatus(studentId: Long, status: AttendanceStatus) {
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    if (row.student.id == studentId) {
                        row.copy(status = status, source = AttendanceSource.MANUAL)
                    } else row
                },
                feedbackMessage = null
            )
        }
    }

    fun updateFeeAmount(studentId: Long, amountText: String) {
        val filtered = amountText.filter { it.isDigit() }.take(7)
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    if (row.student.id == studentId) row.copy(feeAmountText = filtered) else row
                },
                feedbackMessage = null
            )
        }
    }

    fun markAllAbsent() {
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    row.copy(status = AttendanceStatus.ABSENT, source = AttendanceSource.MANUAL)
                },
                feedbackMessage = "Marked all students Absent. Review and tap Save Attendance."
            )
        }
    }

    fun saveAttendance() {
        val cls = _uiState.value.selectedClass ?: return
        val date = _uiState.value.selectedDate
        val rows = _uiState.value.rows
        val invalidFee = rows.firstOrNull { AttendanceCalculator.parseFeeAmountOrNull(it.feeAmountText) == null }
        if (invalidFee != null) {
            _uiState.update { it.copy(feedbackMessage = "Invalid fee amount for ${invalidFee.student.name}.") }
            return
        }
        viewModelScope.launch {
            repository.saveAttendanceDraft(cls.id, date, rows)
            reloadDraft()
            _uiState.update { it.copy(feedbackMessage = "Attendance & fee deposits saved.") }
        }
    }

    fun prepareFaceScan(classId: Long) {
        consecutiveMisses = 0
        viewModelScope.launch {
            val templates = repository.getClassFaceTemplates(classId)
            val draft = repository.loadAttendanceDraft(classId, _uiState.value.selectedDate)
            val students = draft.map { it.student }
            cachedTemplates = templates
            cachedStudentsById = students.associateBy { it.id }
            _scanState.value = FaceScanUiState(
                guidance = if (templates.isEmpty()) {
                    "No enrolled face templates in this class yet. Use Manual Attendance."
                } else {
                    "Center one student face in the frame."
                },
                students = students,
                manualFallbackVisible = templates.isEmpty(),
                templatesLoaded = templates.size
            )
        }
    }

    fun analyzeCameraFrame(bitmap: Bitmap, classId: Long, date: LocalDate) {
        val now = System.currentTimeMillis()
        if (now - lastFrameHandledMs < 900L || cachedTemplates.isEmpty()) {
            if (!bitmap.isRecycled) bitmap.recycle()
            return
        }
        lastFrameHandledMs = now

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                when (val outcome = faceEngine.detectSingleFace(bitmap)) {
                    FaceDetectionOutcome.NoFaceDetected -> {
                        _scanState.update { it.copy(guidance = "No face detected. Center one student face.") }
                    }
                    is FaceDetectionOutcome.MultipleFaces -> {
                        _scanState.update { it.copy(guidance = "Multiple faces detected (${outcome.count}). Show only one student.") }
                    }
                    is FaceDetectionOutcome.PoorPose -> {
                        _scanState.update { it.copy(guidance = outcome.reason) }
                    }
                    is FaceDetectionOutcome.Error -> {
                        _scanState.update { it.copy(guidance = outcome.message, manualFallbackVisible = true) }
                    }
                    is FaceDetectionOutcome.SingleFace -> {
                        val embedding = faceEngine.extractEmbeddingAndRecycle(outcome.faceCrop)
                        val match = faceEngine.matchAgainstClassTemplates(embedding, cachedTemplates)
                        if (match == null) {
                            consecutiveMisses++
                            _scanState.update {
                                it.copy(
                                    guidance = "Face not matched. Hold steady or use manual fallback.",
                                    manualFallbackVisible = consecutiveMisses >= 2
                                )
                            }
                            return@launch
                        }
                        consecutiveMisses = 0
                        val student = cachedStudentsById[match.studentId] ?: return@launch
                        val inserted = repository.markSingleAttendanceIfAbsent(
                            studentId = student.id,
                            classId = classId,
                            date = date,
                            status = AttendanceStatus.PRESENT,
                            source = AttendanceSource.FACE_SCAN,
                            confidenceScore = match.score
                        )
                        val photo = repository.loadDecryptedBitmap(student.photoPath)
                        _scanState.update {
                            it.copy(
                                guidance = if (inserted) {
                                    "${student.name} marked Present (P)."
                                } else {
                                    "${student.name} is already marked for this date."
                                },
                                lastMatch = FaceMatchBanner(
                                    student = student,
                                    photo = photo,
                                    alreadyMarked = !inserted,
                                    score = match.score
                                )
                            )
                        }
                    }
                }
            } catch (oom: OutOfMemoryError) {
                _scanState.update { it.copy(guidance = "Low memory. Use Manual Attendance.", manualFallbackVisible = true) }
            } catch (e: Exception) {
                _scanState.update {
                    it.copy(guidance = e.localizedMessage ?: "Scan error. Try again.", manualFallbackVisible = true)
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun markManualFromScan(studentId: Long, classId: Long, date: LocalDate, status: AttendanceStatus) {
        viewModelScope.launch {
            val student = cachedStudentsById[studentId] ?: return@launch
            val inserted = repository.markSingleAttendanceIfAbsent(
                studentId = studentId,
                classId = classId,
                date = date,
                status = status,
                source = AttendanceSource.MANUAL,
                confidenceScore = null
            )
            _scanState.update {
                it.copy(
                    guidance = if (inserted) {
                        "${student.name} marked ${status.code}."
                    } else {
                        "${student.name} was already marked today."
                    }
                )
            }
        }
    }

    fun toggleManualFallback(visible: Boolean) {
        _scanState.update { it.copy(manualFallbackVisible = visible) }
    }
}
