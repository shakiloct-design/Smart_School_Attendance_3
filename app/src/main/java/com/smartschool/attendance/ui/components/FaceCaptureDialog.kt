package com.smartschool.attendance.ui.components

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smartschool.attendance.R
import com.smartschool.attendance.core.camera.CameraXUtils

/**
 * Full-screen reusable CameraX capture dialog with preview, retake, and front/back lens switch.
 * Used for both Student Face Photo and Aadhaar Card (Front & Back).
 */
@Composable
fun CameraCaptureDialog(
    title: String,
    defaultFrontCamera: Boolean = false,
    onCaptured: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var useFront by remember { mutableStateOf(defaultFrontCamera) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(useFront, capturedBitmap) {
        if (capturedBitmap != null) return@LaunchedEffect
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
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
        }.onFailure { err ->
            cameraError = err.localizedMessage ?: context.getString(R.string.camera_unavailable)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(context)
                if (future.isDone) future.get().unbindAll()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar (clear of status bar / cutout)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        val stale = capturedBitmap
                        capturedBitmap = null
                        if (stale != null && !stale.isRecycled) stale.recycle()
                        onDismiss()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    IconButton(onClick = { useFront = !useFront }, enabled = capturedBitmap == null) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val previewBitmap = capturedBitmap
                    when {
                        previewBitmap != null && !previewBitmap.isRecycled -> Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        cameraError != null -> Text(
                            text = cameraError.orEmpty(),
                            color = Color.White,
                            modifier = Modifier.padding(24.dp)
                        )
                        else -> AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    }
                }

                // Bottom actions sit clearly above the 3-button Android navigation bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                ) {
                    val previewBitmap = capturedBitmap
                    if (previewBitmap != null && !previewBitmap.isRecycled) {
                        OutlinedButton(onClick = {
                            capturedBitmap = null
                            if (!previewBitmap.isRecycled) previewBitmap.recycle()
                        }) {
                            Text(stringResource(R.string.retake), color = Color.White)
                        }
                        Button(onClick = { onCaptured(previewBitmap) }) {
                            Text(stringResource(R.string.confirm))
                        }
                    } else {
                        Button(
                            enabled = cameraError == null,
                            onClick = {
                                imageCapture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            try {
                                                val bmp = CameraXUtils.imageProxyToRotatedBitmap(
                                                    image,
                                                    mirrorHorizontally = useFront,
                                                    maxDimension = CameraXUtils.DEFAULT_MAX_DIMENSION
                                                )
                                                capturedBitmap = bmp
                                            } catch (oom: OutOfMemoryError) {
                                                cameraError = "Not enough memory to capture photo. Please try again."
                                            } catch (e: Exception) {
                                                cameraError = e.localizedMessage ?: "Failed to process captured photo."
                                            } finally {
                                                image.close()
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            cameraError = exception.localizedMessage
                                        }
                                    }
                                )
                            }
                        ) {
                            Text(stringResource(R.string.capture))
                        }
                    }
                }
            }
        }
    }
}
