package com.smartschool.attendance.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartschool.attendance.R
import com.smartschool.attendance.domain.model.AppLanguage
import com.smartschool.attendance.domain.model.ThemeMode
import com.smartschool.attendance.ui.components.SchoolTopBar

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var confirmWipeAadhaar by remember { mutableStateOf(false) }
    var confirmWipeAll by remember { mutableStateOf(false) }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> pendingBackupUri = uri }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestoreUri = uri }

    Scaffold(
        topBar = { SchoolTopBar(stringResource(R.string.tab_settings), onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Theme selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Language selector (English / Hindi)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
            }

            // Half-day counting toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.half_day_rule), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Matches reference sheet (e.g., ASHOK = 17.5, RAJA = 16.5, TOTAL = 88.0).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.countHalfDayAsHalfPresent,
                    onCheckedChange = viewModel::setCountHalfDay
                )
            }

            // Local encrypted backup & restore
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup & Restore", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { backupLauncher.launch("smart_school_backup.ssa-backup") },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.backup_data)) }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.restore_data)) }
                }
            }

            // Privacy delete-data controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy & Data Controls", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { confirmWipeAadhaar = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.wipe_aadhaar_all)) }
                Button(
                    onClick = { confirmWipeAll = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.wipe_all_data)) }
            }

            statusMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    pendingBackupUri?.let { uri ->
        PasswordDialog(
            title = "Encrypt Backup",
            description = "Choose a password (6+ characters). Keep it safe — you will need it to restore.",
            onDismiss = { pendingBackupUri = null },
            onConfirm = { pw ->
                viewModel.createBackup(uri, pw)
                pendingBackupUri = null
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        PasswordDialog(
            title = "Restore Backup",
            description = "Enter the backup password. Current local data will be replaced.",
            onDismiss = { pendingRestoreUri = null },
            onConfirm = { pw ->
                viewModel.restoreBackup(uri, pw)
                pendingRestoreUri = null
            }
        )
    }

    if (confirmWipeAadhaar) {
        AlertDialog(
            onDismissRequest = { confirmWipeAadhaar = false },
            title = { Text(stringResource(R.string.wipe_aadhaar_all)) },
            text = { Text("All encrypted Aadhaar front and back photos will be permanently erased from this device.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteAllAadhaarImages()
                    confirmWipeAadhaar = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipeAadhaar = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (confirmWipeAll) {
        AlertDialog(
            onDismissRequest = { confirmWipeAll = false },
            title = { Text(stringResource(R.string.wipe_all_data)) },
            text = { Text("This permanently deletes all classes, students, attendance logs, fee deposits, face templates, and Aadhaar images.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.wipeAllLocalData()
                        confirmWipeAll = false
                    }
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipeAll = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun PasswordDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(enabled = password.length >= 6, onClick = { onConfirm(password) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
