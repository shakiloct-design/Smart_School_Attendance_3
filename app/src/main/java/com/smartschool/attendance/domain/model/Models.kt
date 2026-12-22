package com.smartschool.attendance.domain.model

import java.time.LocalDate
import java.time.YearMonth

data class SchoolClass(
    val id: Long,
    val name: String,
    val isArchived: Boolean,
    val studentCount: Int = 0
)

data class Student(
    val id: Long,
    val classId: Long,
    val className: String = "",
    val name: String,
    val designation: Designation,
    val photoPath: String?,
    val aadhaarFrontPath: String?,
    val aadhaarBackPath: String?,
    val hasFaceTemplate: Boolean,
    val embeddingModelId: String? = null
)

data class AttendanceDraftRow(
    val student: Student,
    val status: AttendanceStatus?,
    val feeAmountText: String,
    val source: AttendanceSource = AttendanceSource.MANUAL,
    val alreadySaved: Boolean = false
)

data class MonthlyStudentReportRow(
    val serialNumber: Int,
    val student: Student,
    val dailyStatuses: Map<Int, AttendanceStatus>,
    val totalPresent: Double,
    val totalFeeDepositInr: Int
)

data class MonthlyClassReport(
    val schoolClass: SchoolClass,
    val yearMonth: YearMonth,
    val daysInMonth: Int,
    val sundayDays: Set<Int>,
    val rows: List<MonthlyStudentReportRow>,
    val grandTotalPresent: Double,
    val grandTotalFeeDepositInr: Int,
    val countHalfAsHalfPresent: Boolean
)

data class StudentHistoryEntry(
    val date: LocalDate,
    val status: AttendanceStatus,
    val feeDepositInr: Int,
    val source: AttendanceSource
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val countHalfDayAsHalfPresent: Boolean = true
)

sealed interface SaveResult<out T> {
    data class Success<T>(val value: T) : SaveResult<T>
    data class Error(val message: String) : SaveResult<Nothing>
}
