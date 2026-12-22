package com.smartschool.attendance

import com.google.common.truth.Truth.assertThat
import com.smartschool.attendance.core.util.CalendarUtils
import org.junit.Test
import java.time.YearMonth

class CalendarUtilsTest {

    @Test
    fun februaryDays_handlesLeapAndCommonYears() {
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(2024, 2))).isEqualTo(29)
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(2025, 2))).isEqualTo(28)
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(2026, 2))).isEqualTo(28)
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(2028, 2))).isEqualTo(29)
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(2000, 2))).isEqualTo(29)
        assertThat(CalendarUtils.daysInMonth(YearMonth.of(1900, 2))).isEqualTo(28)
    }

    @Test
    fun sundayDays_matchesOctober2026ReferenceSheet() {
        val sundays = CalendarUtils.sundayDaysInMonth(YearMonth.of(2026, 10))
        assertThat(sundays).containsExactly(4, 11, 18, 25)
    }

    @Test
    fun monthTitleUpper_matchesBannerFormat() {
        assertThat(CalendarUtils.formatMonthTitleUpper(YearMonth.of(2026, 10)))
            .isEqualTo("OCTOBER 2026")
    }
}
