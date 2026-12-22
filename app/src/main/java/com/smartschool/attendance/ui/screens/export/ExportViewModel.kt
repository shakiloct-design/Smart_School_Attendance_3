package com.smartschool.attendance.ui.screens.export

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.core.export.PdfExporter
import com.smartschool.attendance.core.export.ShareHelper
import com.smartschool.attendance.core.export.XlsxExporter
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.data.preferences.SettingsDataStore
import com.smartschool.attendance.domain.model.AppSettings
import com.smartschool.attendance.domain.model.MonthlyClassReport
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth
import javax.inject.Inject

data class ExportUiState(
    val selectedClass: SchoolClass? = null,
    val selectedMonth: YearMonth = YearMonth.of(2026, 10),
    val report: MonthlyClassReport? = null,
    val isGenerating: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AttendanceRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val activeClasses: StateFlow<List<SchoolClass>> = repository.observeClasses(includeArchived = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState

    fun selectClass(schoolClass: SchoolClass) {
        _uiState.update { it.copy(selectedClass = schoolClass, statusMessage = null) }
        refreshPreview()
    }

    fun shiftMonth(deltaMonths: Long) {
        _uiState.update { it.copy(selectedMonth = it.selectedMonth.plusMonths(deltaMonths), statusMessage = null) }
        refreshPreview()
    }

    fun refreshPreview() {
        val cls = _uiState.value.selectedClass ?: return
        val ym = _uiState.value.selectedMonth
        val countHalf = settings.value.countHalfDayAsHalfPresent
        viewModelScope.launch {
            val report = repository.buildMonthlyReport(cls.id, ym, countHalf)
            _uiState.update { it.copy(report = report) }
        }
    }

    fun suggestedFileName(extension: String): String {
        val cls = _uiState.value.selectedClass?.name?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "Class"
        val ym = CalendarUtils.toMonthKey(_uiState.value.selectedMonth)
        return "Attendance_${cls}_${ym}.$extension"
    }

    fun saveXlsxToUri(uri: Uri) = writeToSaf(uri, isPdf = false)
    fun savePdfToUri(uri: Uri) = writeToSaf(uri, isPdf = true)

    private fun writeToSaf(uri: Uri, isPdf: Boolean) {
        val report = _uiState.value.report ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, statusMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        if (isPdf) PdfExporter.writeToStream(report, out)
                        else XlsxExporter.writeToStream(report, out)
                    } ?: error("Could not open file destination.")
                }
            }
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    statusMessage = result.fold(
                        onSuccess = { if (isPdf) "PDF saved locally." else "Excel (.xlsx) saved locally." },
                        onFailure = { err -> err.localizedMessage ?: "Export failed." }
                    )
                )
            }
        }
    }

    fun shareXlsx(toWhatsApp: Boolean) = generateAndShare(isPdf = false, toWhatsApp = toWhatsApp)
    fun sharePdf(toWhatsApp: Boolean) = generateAndShare(isPdf = true, toWhatsApp = toWhatsApp)

    private fun generateAndShare(isPdf: Boolean, toWhatsApp: Boolean) {
        val report = _uiState.value.report ?: return
        val ext = if (isPdf) "pdf" else "xlsx"
        val mime = if (isPdf) ShareHelper.MIME_PDF else ShareHelper.MIME_XLSX
        val subject = "CLASS: ${report.schoolClass.name} | ${CalendarUtils.formatMonthTitleUpper(report.yearMonth)}"

        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, statusMessage = null) }
            val fileResult = withContext(Dispatchers.IO) {
                runCatching {
                    val file: File = ShareHelper.createExportCacheFile(context, suggestedFileName(ext))
                    file.outputStream().use { out ->
                        if (isPdf) PdfExporter.writeToStream(report, out)
                        else XlsxExporter.writeToStream(report, out)
                    }
                    file
                }
            }
            fileResult.onSuccess { file ->
                if (toWhatsApp) ShareHelper.shareToWhatsApp(context, file, mime, subject)
                else ShareHelper.shareFile(context, file, mime, subject)
            }
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    statusMessage = fileResult.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }
}
