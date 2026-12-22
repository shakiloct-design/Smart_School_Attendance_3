package com.smartschool.attendance

import com.google.common.truth.Truth.assertThat
import com.smartschool.attendance.core.util.AttendanceCalculator
import com.smartschool.attendance.domain.model.AttendanceStatus
import org.junit.Test

class AttendanceCalculatorTest {

    @Test
    fun totalPresent_countsHalfDayAsPointFiveWhenEnabled() {
        val statuses = List(17) { AttendanceStatus.PRESENT } + AttendanceStatus.HALF_OR_HOLIDAY
        val total = AttendanceCalculator.calculateTotalPresent(statuses, countHalfAsHalfPresent = true)
        assertThat(total).isWithin(0.001).of(17.5)
    }

    @Test
    fun totalPresent_ignoresHolidayWhenHalfDayDisabled() {
        val statuses = List(17) { AttendanceStatus.PRESENT } + AttendanceStatus.HALF_OR_HOLIDAY
        val total = AttendanceCalculator.calculateTotalPresent(statuses, countHalfAsHalfPresent = false)
        assertThat(total).isWithin(0.001).of(17.0)
    }

    @Test
    fun seedClassTotal_matchesReferenceSpreadsheet88Point0() {
        val rahul = 26.0
        val suresh = 1.0
        val kamlesh = 25.0
        val ashok = AttendanceCalculator.calculateTotalPresent(
            List(17) { AttendanceStatus.PRESENT } + AttendanceStatus.HALF_OR_HOLIDAY,
            countHalfAsHalfPresent = true
        )
        val raju = 1.0
        val raja = AttendanceCalculator.calculateTotalPresent(
            List(16) { AttendanceStatus.PRESENT } + AttendanceStatus.HALF_OR_HOLIDAY,
            countHalfAsHalfPresent = true
        )
        val ramu = 1.0

        assertThat(rahul + suresh + kamlesh + ashok + raju + raja + ramu).isWithin(0.001).of(88.0)
    }

    @Test
    fun feeParsing_allowsBlankAndZero_rejectsNegativeAndText() {
        assertThat(AttendanceCalculator.parseFeeAmountOrNull("")).isEqualTo(0)
        assertThat(AttendanceCalculator.parseFeeAmountOrNull("0")).isEqualTo(0)
        assertThat(AttendanceCalculator.parseFeeAmountOrNull("1000")).isEqualTo(1000)
        assertThat(AttendanceCalculator.parseFeeAmountOrNull("-50")).isNull()
        assertThat(AttendanceCalculator.parseFeeAmountOrNull("abc")).isNull()
    }
}
