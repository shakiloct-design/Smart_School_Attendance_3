package com.smartschool.attendance.domain.model

import androidx.annotation.StringRes
import com.smartschool.attendance.R

enum class Designation(
    val shortCode: String,
    @StringRes val labelRes: Int
) {
    MONITOR("MON", R.string.des_monitor),
    STUDENT("STU", R.string.des_student),
    HEAD_BOY("HBY", R.string.des_head_boy),
    HEAD_GIRL("HGR", R.string.des_head_girl);

    companion object {
        fun fromNameOrCode(value: String): Designation =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.shortCode.equals(value, ignoreCase = true)
            } ?: STUDENT
    }
}
