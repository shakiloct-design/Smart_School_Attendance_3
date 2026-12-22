package com.smartschool.attendance.ui.screens.attendance

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartschool.attendance.R
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.ui.components.CameraPermissionGate
import com.smartschool.attendance.ui.components.ClassSelectorDropdown
import com.smartschool.attendance.ui.components.SchoolTopBar
import java.time.LocalDate

@Composable
fun MarkAttendanceScreen(
    onBack: () -> Unit,
    onStartFaceScan: (classId: Long, dateIso: String) -> Unit,
    viewModel: MarkAttendanceViewModel = hiltViewModel()
) {
    val classes by viewModel.activeClasses.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var requestCameraPermission by remember { mutableStateOf(false) }

    LaunchedEffect(classes) {
        if (state.selectedClass == null && classes.isNotEmpty()) {
            viewModel.selectClass(classes.first())
        } else if (state.selectedClass != null) {
            viewModel.reloadDraft()
        }
    }

    Scaffold(
        topBar = { SchoolTopBar(stringResource(R.string.menu_mark_attendance), onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClassSelectorDropdown(
                    classes = classes,
                    selectedClass = state.selectedClass,
                    label = stringResource(R.string.select_class),
                    onSelect = viewModel::selectClass,
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = {
                        val d = state.selectedDate
                        DatePickerDialog(
                            context,
                            { _, y, m, day -> viewModel.selectDate(LocalDate.of(y, m + 1, day)) },
                            d.year,
                            d.monthValue - 1,
                            d.dayOfMonth
                        ).show()
                    },
                    modifier = Modifier.height(56.dp)
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = "Pick date")
                    Spacer(Modifier.width(6.dp))
                    Text(state.selectedDate.toString())
                }
            }

            // Primary Face Attendance trigger
            Button(
                onClick = { requestCameraPermission = true },
                enabled = state.selectedClass != null,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.start_face_attendance))
            }

            state.feedbackMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.rows, key = { it.student.id }) { row ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.student.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${row.student.designation.shortCode} · ${row.status?.code ?: "Unmarked"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = row.feeAmountText,
                                    onValueChange = { viewModel.updateFeeAmount(row.student.id, it) },
                                    label = { Text("Fee (₹)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(116.dp)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AttendanceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = row.status == st,
                                        onClick = { viewModel.updateStatus(row.student.id, st) },
                                        label = { Text(st.code) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::markAllAbsent,
                    enabled = state.rows.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(stringResource(R.string.mark_all_absent))
                }
                Button(
                    onClick = viewModel::saveAttendance,
                    enabled = state.rows.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(stringResource(R.string.save_attendance))
                }
            }
        }
    }

    if (requestCameraPermission) {
        val targetClass = state.selectedClass
        CameraPermissionGate(
            onPermissionGranted = {
                requestCameraPermission = false
                if (targetClass != null) {
                    onStartFaceScan(targetClass.id, state.selectedDate.toString())
                }
            },
            onDismiss = { requestCameraPermission = false }
        )
    }
}
