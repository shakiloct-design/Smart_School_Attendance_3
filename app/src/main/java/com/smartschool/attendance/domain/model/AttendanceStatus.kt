package com.smartschool.attendance.domain.model

enum class AttendanceStatus(val code: String) {
    PRESENT("P"),
    ABSENT("A"),
    HALF_OR_HOLIDAY("H"),
    LEAVE("L");

    companion object {
        fun fromCode(code: String?): AttendanceStatus? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class AttendanceSource {
    FACE_SCAN,
    MANUAL
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val tag: String, val displayName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी")
}
