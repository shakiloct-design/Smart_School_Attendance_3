package com.smartschool.attendance.ui.screens.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.data.preferences.SettingsDataStore
import com.smartschool.attendance.domain.model.AppSettings
import com.smartschool.attendance.domain.model.MonthlyClassReport
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.model.Student
import com.smartschool.attendance.domain.model.StudentHistoryEntry
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class ReportsUiState(
    val selectedClass: SchoolClass? = null,
    val selectedMonth: YearMonth = YearMonth.of(2026, 10),
    val report: MonthlyClassReport? = null,
    val selectedStudent: Student? = null,
    val studentHistory: List<StudentHistoryEntry> = emptyList()
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: AttendanceRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val classes: StateFlow<List<SchoolClass>> = repository.observeClasses(includeArchived = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<List<Student>> = _searchQuery
        .flatMapLatest { q -> repository.searchStudents(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    fun selectClass(schoolClass: SchoolClass) {
        _uiState.update { it.copy(selectedClass = schoolClass) }
        loadReport()
    }

    fun shiftMonth(delta: Long) {
        _uiState.update { it.copy(selectedMonth = it.selectedMonth.plusMonths(delta)) }
        loadReport()
    }

    private fun loadReport() {
        val cls = _uiState.value.selectedClass ?: return
        val ym = _uiState.value.selectedMonth
        viewModelScope.launch {
            val report = repository.buildMonthlyReport(cls.id, ym, settings.value.countHalfDayAsHalfPresent)
            _uiState.update { it.copy(report = report) }
        }
    }

    fun openStudentHistory(student: Student) {
        viewModelScope.launch {
            val history = repository.getStudentHistory(student.id)
            _uiState.update { it.copy(selectedStudent = student, studentHistory = history) }
        }
    }

    fun dismissStudentHistory() {
        _uiState.update { it.copy(selectedStudent = null, studentHistory = emptyList()) }
    }

    fun deleteAadhaarForStudent(studentId: Long) {
        viewModelScope.launch {
            repository.deleteStudentAadhaarImages(studentId)
            val refreshed = repository.getStudentById(studentId)
            _uiState.update { it.copy(selectedStudent = refreshed) }
        }
    }
}
