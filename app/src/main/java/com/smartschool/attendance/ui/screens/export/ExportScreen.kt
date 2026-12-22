package com.smartschool.attendance.ui.screens.export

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.smartschool.attendance.core.export.ShareHelper
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.ui.components.ClassSelectorDropdown
import com.smartschool.attendance.ui.components.SchoolTopBar
import java.util.Locale

@Composable
fun ExportScreen(
    onBack: () -> Unit,
    viewModel: ExportViewModel = hiltViewModel()
) {
    val classes by viewModel.activeClasses.collectAsState()
    val state by viewModel.uiState.collectAsState()

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ShareHelper.MIME_XLSX)
    ) { uri -> uri?.let(viewModel::saveXlsxToUri) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ShareHelper.MIME_PDF)
    ) { uri -> uri?.let(viewModel::savePdfToUri) }

    LaunchedEffect(classes) {
        if (state.selectedClass == null && classes.isNotEmpty()) {
            viewModel.selectClass(classes.first())
        }
    }

    Scaffold(
        topBar = { SchoolTopBar(stringResource(R.string.menu_export_attendance), onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ClassSelectorDropdown(
                classes = classes,
                selectedClass = state.selectedClass,
                label = stringResource(R.string.select_class),
                onSelect = viewModel::selectClass,
                modifier = Modifier.fillMaxWidth()
            )

            // Month/Year selector
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { viewModel.shiftMonth(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = CalendarUtils.formatMonthTitleUpper(state.selectedMonth),
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = { viewModel.shiftMonth(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
            }

            if (state.isGenerating) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            state.report?.let { report ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CLASS: ${report.schoolClass.name} | ${CalendarUtils.formatMonthTitleUpper(report.yearMonth)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Students: ${report.rows.size} · Days: ${report.daysInMonth} (Sundays shaded)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "TOTAL Present: ${String.format(Locale.US, "%.1f", report.grandTotalPresent)} · TOTAL Fee Deposit: ₹${report.grandTotalFeeDepositInr}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Excel XLSX actions
                Text(stringResource(R.string.export_xlsx), style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.shareXlsx(toWhatsApp = true) },
                        modifier = Modifier.weight(1f)
                    ) { Text("WhatsApp") }
                    OutlinedButton(
                        onClick = { viewModel.shareXlsx(toWhatsApp = false) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.share_sheet)) }
                    OutlinedButton(
                        onClick = { saveXlsxLauncher.launch(viewModel.suggestedFileName("xlsx")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save") }
                }

                // PDF actions
                Text(stringResource(R.string.export_pdf), style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.sharePdf(toWhatsApp = true) },
                        modifier = Modifier.weight(1f)
                    ) { Text("WhatsApp") }
                    OutlinedButton(
                        onClick = { viewModel.sharePdf(toWhatsApp = false) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.share_sheet)) }
                    OutlinedButton(
                        onClick = { savePdfLauncher.launch(viewModel.suggestedFileName("pdf")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save") }
                }
            }

            state.statusMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
