package com.smartschool.attendance.ui.screens.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartschool.attendance.R
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.ui.components.ClassSelectorDropdown
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val classes by viewModel.classes.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()

    LaunchedEffect(classes) {
        if (state.selectedClass == null && classes.isNotEmpty()) {
            viewModel.selectClass(classes.first())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_reports_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.tab_settings))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::updateSearch,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text(stringResource(R.string.search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            if (query.isNotBlank()) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(searchResults, key = { it.id }) { student ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.openStudentHistory(student) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(student.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${student.className} · ${student.designation.shortCode}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                ClassSelectorDropdown(
                    classes = classes,
                    selectedClass = state.selectedClass,
                    label = stringResource(R.string.select_class),
                    onSelect = viewModel::selectClass,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { viewModel.shiftMonth(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(CalendarUtils.formatMonthTitleUpper(state.selectedMonth), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { viewModel.shiftMonth(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }

                state.report?.let { report ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Present: ${String.format(Locale.US, "%.1f", report.grandTotalPresent)}", style = MaterialTheme.typography.titleMedium)
                            Text("Fees: ₹${report.grandTotalFeeDepositInr}", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(report.rows, key = { it.student.id }) { row ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.openStudentHistory(row.student) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${row.serialNumber}. ${row.student.name}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = row.student.designation.shortCode,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${String.format(Locale.US, "%.1f", row.totalPresent)} days", style = MaterialTheme.typography.titleMedium)
                                        Text("₹${row.totalFeeDepositInr}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedStudent?.let { student ->
        AlertDialog(
            onDismissRequest = viewModel::dismissStudentHistory,
            title = { Text("${student.name} (${student.designation.shortCode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.studentHistory.isEmpty()) {
                        Text("No attendance history recorded yet.")
                    } else {
                        state.studentHistory.take(15).forEach { entry ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(entry.date.toString())
                                Text("${entry.status.code}  ·  ₹${entry.feeDepositInr}")
                            }
                        }
                    }
                    if (student.aadhaarFrontPath != null || student.aadhaarBackPath != null) {
                        OutlinedButton(
                            onClick = { viewModel.deleteAadhaarForStudent(student.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.delete_aadhaar_only))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = viewModel::dismissStudentHistory) { Text(stringResource(R.string.close)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissStudentHistory) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
