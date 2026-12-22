package com.smartschool.attendance.ui.screens.settings

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.core.security.BackupManager
import com.smartschool.attendance.data.preferences.SettingsDataStore
import com.smartschool.attendance.domain.model.AppLanguage
import com.smartschool.attendance.domain.model.AppSettings
import com.smartschool.attendance.domain.model.ThemeMode
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val repository: AttendanceRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsDataStore.setLanguage(language)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
        }
    }

    fun setCountHalfDay(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setCountHalfDayAsHalfPresent(enabled) }
    }

    fun createBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            val res = backupManager.exportEncryptedBackup(uri, password)
            _statusMessage.value = res.fold(
                onSuccess = { "Encrypted backup saved." },
                onFailure = { it.localizedMessage ?: "Backup failed." }
            )
        }
    }

    fun restoreBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            val res = backupManager.restoreEncryptedBackup(uri, password)
            _statusMessage.value = res.fold(
                onSuccess = { "Backup restored successfully." },
                onFailure = { it.localizedMessage ?: "Restore failed (check password)." }
            )
        }
    }

    fun deleteAllAadhaarImages() {
        viewModelScope.launch {
            repository.deleteAllAadhaarImages()
            _statusMessage.value = "All Aadhaar card images deleted from private storage."
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            repository.wipeAllLocalData()
            _statusMessage.value = "All local data and encrypted media erased."
        }
    }
}
