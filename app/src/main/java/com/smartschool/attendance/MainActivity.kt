package com.smartschool.attendance

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.smartschool.attendance.data.preferences.SettingsDataStore
import com.smartschool.attendance.domain.model.AppSettings
import com.smartschool.attendance.domain.model.ThemeMode
import com.smartschool.attendance.ui.navigation.AppNavGraph
import com.smartschool.attendance.ui.theme.SmartSchoolTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsDataStore.settings.collectAsState(initial = AppSettings())
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SmartSchoolTheme(darkTheme = darkTheme) {
                AppNavGraph()
            }
        }
    }
}
