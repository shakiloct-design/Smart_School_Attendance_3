package com.smartschool.attendance.ui.screens.students

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartschool.attendance.R
import com.smartschool.attendance.domain.model.Designation
import com.smartschool.attendance.ui.components.CameraCaptureDialog
import com.smartschool.attendance.ui.components.CameraPermissionGate
import com.smartschool.attendance.ui.components.ClassSelectorDropdown
import com.smartschool.attendance.ui.components.SchoolTopBar

private enum class CaptureTarget { PHOTO, AADHAAR_FRONT, AADHAAR_BACK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    onBack: () -> Unit,
    viewModel: AddStudentViewModel = hiltViewModel()
) {
    val classes by viewModel.activeClasses.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Prevent screenshots / recents thumbnails while Aadhaar previews may be visible
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    LaunchedEffect(classes) {
        if (state.selectedClass == null && classes.isNotEmpty()) {
            viewModel.selectClass(classes.first())
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            snackbarHostState.showSnackbar(message)
        }
    }

    var pendingTarget by remember { mutableStateOf<CaptureTarget?>(null) }
    var activeCameraTarget by remember { mutableStateOf<CaptureTarget?>(null) }
    var designationExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { SchoolTopBar(stringResource(R.string.menu_add_student), onBack) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (classes.isEmpty()) {
                Text(stringResource(R.string.no_classes_hint), color = MaterialTheme.colorScheme.error)
            } else {
                ClassSelectorDropdown(
                    classes = classes,
                    selectedClass = state.selectedClass,
                    label = stringResource(R.string.select_class),
                    onSelect = viewModel::selectClass,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = state.studentName,
                onValueChange = viewModel::updateName,
                label = { Text(stringResource(R.string.student_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(
                expanded = designationExpanded,
                onExpandedChange = { designationExpanded = !designationExpanded }
            ) {
                OutlinedTextField(
                    value = "${stringResource(state.designation.labelRes)} (${state.designation.shortCode})",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.student_designation_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = designationExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = designationExpanded,
                    onDismissRequest = { designationExpanded = false }
                ) {
                    Designation.entries.forEach { role ->
                        DropdownMenuItem(
                            text = { Text("${stringResource(role.labelRes)} (${role.shortCode})") },
                            onClick = {
                                viewModel.selectDesignation(role)
                                designationExpanded = false
                            }
                        )
                    }
                }
            }

            // Student Photo capture card
            CaptureCard(
                title = stringResource(R.string.student_photo_label),
                bitmap = state.studentPhoto,
                helper = state.faceStatusMessage,
                isLoading = state.isProcessingFace,
                onCaptureClick = { pendingTarget = CaptureTarget.PHOTO }
            )

            // Aadhaar card both sides
            Text(
                text = stringResource(R.string.privacy_aadhaar_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CaptureCard(
                    title = stringResource(R.string.aadhaar_front_label),
                    bitmap = state.aadhaarFront,
                    helper = null,
                    isLoading = false,
                    onCaptureClick = { pendingTarget = CaptureTarget.AADHAAR_FRONT },
                    modifier = Modifier.weight(1f)
                )
                CaptureCard(
                    title = stringResource(R.string.aadhaar_back_label),
                    bitmap = state.aadhaarBack,
                    helper = null,
                    isLoading = false,
                    onCaptureClick = { pendingTarget = CaptureTarget.AADHAAR_BACK },
                    modifier = Modifier.weight(1f)
                )
            }

            state.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            state.successMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = viewModel::saveStudent,
                enabled = !state.isSaving && !state.isProcessingFace && classes.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving…")
                } else {
                    Text(stringResource(R.string.save))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    pendingTarget?.let { target ->
        CameraPermissionGate(
            onPermissionGranted = {
                activeCameraTarget = target
                pendingTarget = null
            },
            onDismiss = { pendingTarget = null }
        )
    }

    activeCameraTarget?.let { target ->
        val title = when (target) {
            CaptureTarget.PHOTO -> stringResource(R.string.student_photo_label)
            CaptureTarget.AADHAAR_FRONT -> stringResource(R.string.aadhaar_front_label)
            CaptureTarget.AADHAAR_BACK -> stringResource(R.string.aadhaar_back_label)
        }
        CameraCaptureDialog(
            title = title,
            defaultFrontCamera = target == CaptureTarget.PHOTO,
            onCaptured = { bmp ->
                when (target) {
                    CaptureTarget.PHOTO -> viewModel.setStudentPhoto(bmp)
                    CaptureTarget.AADHAAR_FRONT -> viewModel.setAadhaarFront(bmp)
                    CaptureTarget.AADHAAR_BACK -> viewModel.setAadhaarBack(bmp)
                }
                activeCameraTarget = null
            },
            onDismiss = { activeCameraTarget = null }
        )
    }
}

@Composable
private fun CaptureCard(
    title: String,
    bitmap: Bitmap?,
    helper: String?,
    isLoading: Boolean,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(128.dp)
                )
            }
            if (!helper.isNullOrBlank()) {
                Text(helper, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onCaptureClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (bitmap == null) R.string.capture else R.string.retake))
            }
        }
    }
}
