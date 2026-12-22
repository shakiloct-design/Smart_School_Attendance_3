package com.smartschool.attendance.core.util

import com.smartschool.attendance.domain.model.AttendanceStatus

object AttendanceCalculator {

    /**
     * Computes Total Present for a month.
     * - P (Present) = 1.0
     * - H (Half-Day / Holiday) = 0.5 when [countHalfAsHalfPresent] is true, else 0.0
     * - A (Absent) / L (Leave) = 0.0
     */
    fun calculateTotalPresent(
        statuses: Collection<AttendanceStatus>,
        countHalfAsHalfPresent: Boolean
    ): Double {
        var total = 0.0
        statuses.forEach { status ->
            when (status) {
                AttendanceStatus.PRESENT -> total += 1.0
                AttendanceStatus.HALF_OR_HOLIDAY -> if (countHalfAsHalfPresent) total += 0.5
                AttendanceStatus.ABSENT, AttendanceStatus.LEAVE -> Unit
            }
        }
        return total
    }

    /**
     * Parses a Fee Deposit input field allowing blank or "0".
     * Returns null if negative or non-numeric.
     */
    fun parseFeeAmountOrNull(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0
        val value = trimmed.toIntOrNull() ?: return null
        return if (value >= 0) value else null
    }
}
