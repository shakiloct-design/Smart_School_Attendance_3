package com.smartschool.attendance.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartschool.attendance.domain.model.AppLanguage
import com.smartschool.attendance.domain.model.AppSettings
import com.smartschool.attendance.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val COUNT_HALF_DAY = booleanPreferencesKey("count_half_day_as_half_present")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM

        val lang = prefs[Keys.LANGUAGE]?.let { tag ->
            AppLanguage.entries.firstOrNull { it.tag == tag }
        } ?: AppLanguage.ENGLISH

        AppSettings(
            themeMode = theme,
            language = lang,
            countHalfDayAsHalfPresent = prefs[Keys.COUNT_HALF_DAY] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setCountHalfDayAsHalfPresent(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COUNT_HALF_DAY] = enabled }
    }
}
