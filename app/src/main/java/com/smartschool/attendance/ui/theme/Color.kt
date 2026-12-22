package com.smartschool.attendance.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Clean, school-friendly palette with strong WCAG AA contrast
val SchoolIndigo = Color(0xFF1E4E79)
val SchoolIndigoDark = Color(0xFF91C2EE)
val SchoolTeal = Color(0xFF0F766E)
val SchoolAmber = Color(0xFFB45309)
val SchoolCrimson = Color(0xFFB91C1C)
val SchoolGreen = Color(0xFF15803D)

val LightColorScheme = lightColorScheme(
    primary = SchoolIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6F5),
    onPrimaryContainer = Color(0xFF0B2540),
    secondary = SchoolTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF083A36),
    tertiary = SchoolAmber,
    onTertiary = Color.White,
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE9EDF2),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = SchoolCrimson,
    onError = Color.White
)

val DarkColorScheme = darkColorScheme(
    primary = SchoolIndigoDark,
    onPrimary = Color(0xFF062038),
    primaryContainer = Color(0xFF193C5C),
    onPrimaryContainer = Color(0xFFD6E6F5),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF451A03),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF182234),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF243247),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A)
)
