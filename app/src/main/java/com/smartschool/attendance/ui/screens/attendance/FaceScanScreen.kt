package com.smartschool.attendance.ui.screens.attendance

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smartschool.attendance.R
import com.smartschool.attendance.core.camera.CameraXUtils
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.domain.model.AttendanceStatus
import com.smartschool.attendance.domain.model.Student
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceScanScreen(
    classId: Long,
    dateIso: String,
    onBack: () -> Unit,
    viewModel: MarkAttendanceViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scanState by viewModel.scanState.collectAsState()
    val date = remember(dateIso) { CalendarUtils.parseIsoDate(dateIso) }

    var useFront by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var manualStudent by remember { mutableStateOf<Student?>(null) }
    var studentMenuOpen by remember { mutableStateOf(false) }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(classId) {
        viewModel.prepareFaceScan(classId)
    }

    LaunchedEffect(useFront) {
        cameraError = null
        runCatching {
            val provider = CameraXUtils.getCameraProvider(context)
            val preferred = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val selector = when {
                CameraXUtils.hasCamera(provider, preferred) -> preferred
                CameraXUtils.hasCamera(provider, CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                CameraXUtils.hasCamera(provider, CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> error(context.getString(R.string.camera_unavailable))
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .apply {
                    setAnalyzer(analyzerExecutor) { imageProxy ->
                        val bmp = runCatching {
                            CameraXUtils.imageProxyToRotatedBitmap(imageProxy, mirrorHorizontally = useFront)
                        }.getOrNull()
                        imageProxy.close()
                        if (bmp != null) {
                            viewModel.analyzeCameraFrame(bmp, classId, date)
                        }
                    }
                }

            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
        }.onFailure { err ->
            cameraError = err.localizedMessage ?: context.getString(R.string.camera_unavailable)
            viewModel.toggleManualFallback(true)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(context)
                if (future.isDone) future.get().unbindAll()
            }
            analyzerExecutor.shutdown()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (cameraError == null) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            } else {
                Text(
                    text = cameraError.orEmpty(),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }

            // Top overlay bar (clear of status bar / cutout)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.start_face_attendance), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(dateIso, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = { useFront = !useFront }) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Switch lens", tint = Color.White)
                }
            }

            // Bottom guidance, animated match confirmation & manual fallback (clear of 3-button nav bar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedVisibility(
                    visible = scanState.lastMatch != null,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut()
                ) {
                    scanState.lastMatch?.let { banner ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val photo = banner.photo
                                if (photo != null && !photo.isRecycled) {
                                    Image(
                                        bitmap = photo.asImageBitmap(),
                                        contentDescription = banner.student.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp).clip(CircleShape)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(banner.student.name, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "${banner.student.designation.shortCode} · ${
                                            if (banner.alreadyMarked) stringResource(R.string.face_duplicate)
                                            else stringResource(R.string.face_marked_present)
                                        }",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (banner.alreadyMarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (banner.alreadyMarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }

                Text(scanState.guidance, color = Color.White, style = MaterialTheme.typography.bodyLarge)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { viewModel.toggleManualFallback(!scanState.manualFallbackVisible) }) {
                        Text(stringResource(R.string.manual_fallback), color = Color.White)
                    }
                    Button(onClick = onBack) { Text(stringResource(R.string.close)) }
                }

                AnimatedVisibility(visible = scanState.manualFallbackVisible) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = studentMenuOpen,
                                onExpandedChange = { studentMenuOpen = !studentMenuOpen }
                            ) {
                                OutlinedTextField(
                                    value = manualStudent?.name ?: "Select student",
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentMenuOpen) },
                                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = studentMenuOpen,
                                    onDismissRequest = { studentMenuOpen = false }
                                ) {
                                    scanState.students.forEach { st ->
                                        DropdownMenuItem(
                                            text = { Text("${st.name} (${st.designation.shortCode})") },
                                            onClick = {
                                                manualStudent = st
                                                studentMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AttendanceStatus.entries.forEach { status ->
                                    Button(
                                        enabled = manualStudent != null,
                                        onClick = {
                                            manualStudent?.let { st ->
                                                viewModel.markManualFromScan(st.id, classId, date, status)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(status.code)
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }
            }
        }
    }
}
