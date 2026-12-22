package com.smartschool.attendance

import com.google.common.truth.Truth.assertThat
import com.smartschool.attendance.core.export.XlsxExporter
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.domain.model.Designation
import com.smartschool.attendance.domain.model.MonthlyClassReport
import com.smartschool.attendance.domain.model.MonthlyStudentReportRow
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.model.Student
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.YearMonth
import java.util.zip.ZipInputStream

class XlsxExporterTest {

    @Test
    fun writeToStream_generatesValidOoxmlArchiveWithExpectedHeadersAndFormulas() {
        val ym = YearMonth.of(2026, 10)
        val report = MonthlyClassReport(
            schoolClass = SchoolClass(id = 1, name = "7-A", isArchived = false, studentCount = 2),
            yearMonth = ym,
            daysInMonth = CalendarUtils.daysInMonth(ym),
            sundayDays = CalendarUtils.sundayDaysInMonth(ym),
            rows = listOf(
                MonthlyStudentReportRow(
                    serialNumber = 1,
                    student = Student(1, 1, "7-A", "RAHUL", Designation.MONITOR, null, null, null, false),
                    dailyStatuses = mapOf(1 to AttendanceStatus.PRESENT, 2 to AttendanceStatus.PRESENT),
                    totalPresent = 2.0,
                    totalFeeDepositInr = 1000
                ),
                MonthlyStudentReportRow(
                    serialNumber = 2,
                    student = Student(2, 1, "7-A", "ASHOK", Designation.STUDENT, null, null, null, false),
                    dailyStatuses = mapOf(13 to AttendanceStatus.PRESENT, 14 to AttendanceStatus.HALF_OR_HOLIDAY),
                    totalPresent = 1.5,
                    totalFeeDepositInr = 400
                )
            ),
            grandTotalPresent = 3.5,
            grandTotalFeeDepositInr = 1400,
            countHalfAsHalfPresent = true
        )

        val baos = ByteArrayOutputStream()
        XlsxExporter.writeToStream(report, baos)

        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertThat(entries).containsAtLeast(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/styles.xml",
            "xl/worksheets/sheet1.xml"
        )

        val sheetXml = XlsxExporter.buildWorksheetXmlForTest(report)
        assertThat(sheetXml).contains("CLASS: 7-A  |  OCTOBER 2026")
        assertThat(sheetXml).contains(">MON<")
        assertThat(sheetXml).contains(">STU<")
        assertThat(sheetXml).contains("SUM(AI4:AI5)")
        assertThat(sheetXml).contains("SUM(AJ4:AJ5)")
    }
}
