package com.smartschool.attendance.core.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object CalendarUtils {

    private val MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun daysInMonth(yearMonth: YearMonth): Int = yearMonth.lengthOfMonth()

    fun isLeapYear(year: Int): Boolean = YearMonth.of(year, 2).isLeapYear

    fun sundayDaysInMonth(yearMonth: YearMonth): Set<Int> {
        val sundays = mutableSetOf<Int>()
        val length = yearMonth.lengthOfMonth()
        for (day in 1..length) {
            if (yearMonth.atDay(day).dayOfWeek == DayOfWeek.SUNDAY) {
                sundays.add(day)
            }
        }
        return sundays
    }

    fun formatMonthTitleUpper(yearMonth: YearMonth): String =
        yearMonth.format(MONTH_YEAR_FORMATTER).uppercase(Locale.ENGLISH)

    fun toMonthKey(yearMonth: YearMonth): String =
        String.format(Locale.US, "%04d-%02d", yearMonth.year, yearMonth.monthValue)

    fun toIsoDate(date: LocalDate): String = date.toString()

    fun parseIsoDate(iso: String): LocalDate = LocalDate.parse(iso)
}
