package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.offline.CaptureQualityHint
import com.example.data.offline.PhotoQualityAssessment
import com.example.data.offline.PhotoQualityGate
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@Composable
fun GuidedCameraCaptureModal(
    strings: UiStrings,
    followUpGhostBitmap: Bitmap? = null,
    onCapturedUri: (Uri) -> Unit,
    onFallbackSystemCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var quality by remember {
        mutableStateOf(
            PhotoQualityAssessment(
                hint = CaptureQualityHint.HOLD_STEADY,
                isAcceptable = false,
                lumaMean = 128.0,
                sharpnessScore = 10.0,
                subjectSpreadRatio = 0.2
            )
        )
    }
    var useAnyway by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdownNow()
        }
    }

    val hintText = when (quality.hint) {
        CaptureQualityHint.READY -> strings.guidedCaptureReady
        CaptureQualityHint.MOVE_CLOSER -> strings.guidedCaptureMoveCloser
        CaptureQualityHint.MORE_LIGHT -> strings.guidedCaptureMoreLight
        CaptureQualityHint.HOLD_STEADY -> strings.guidedCaptureHoldSteady
    }
    val canCapture = (quality.isAcceptable || useAnyway) && !isCapturing && !cameraError && imageCapture != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("guided_camera_modal")
        ) {
            if (!cameraError) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    surfaceProvider = previewView.surfaceProvider
                                }
                                val capture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .apply {
                                        var lastCheckMs = 0L
                                        setAnalyzer(analysisExecutor) { proxy ->
                                            try {
                                                val now = System.currentTimeMillis()
                                                if (now - lastCheckMs >= 260L) {
                                                    lastCheckMs = now
                                                    val assessment = analyzeImageProxyYPlane(proxy)
                                                    mainExecutor.execute { quality = assessment }
                                                }
                                            } finally {
                                                proxy.close()
                                            }
                                        }
                                    }

                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture,
                                    analysis
                                )
                                imageCapture = capture
                            } catch (e: Exception) {
                                Log.w("GuidedCamera", "CameraX bind failed; fallback offered", e)
                                cameraError = true
                            }
                        }, mainExecutor)
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 30% ghost overlay for follow-up scans to match framing
            if (followUpGhostBitmap != null && !cameraError) {
                Image(
                    bitmap = followUpGhostBitmap.asImageBitmap(),
                    contentDescription = strings.guidedCaptureGhostHint,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.30f)
                        .testTag("guided_camera_ghost_overlay")
                )
            }

            // Leaf framing bracket overlay
            val bracketColor = if (quality.isAcceptable) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameW = size.width * 0.72f
                val frameH = size.height * 0.44f
                val left = (size.width - frameW) / 2f
                val top = (size.height - frameH) / 2f
                val corner = 38f
                val stroke = 6f

                drawRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset.Zero,
                    size = Size(size.width, top)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(0f, top + frameH),
                    size = Size(size.width, size.height - (top + frameH))
                )

                // Top-left
                drawLine(bracketColor, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left, top), Offset(left, top + corner), stroke, StrokeCap.Round)
                // Top-right
                drawLine(bracketColor, Offset(left + frameW, top), Offset(left + frameW - corner, top), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left + frameW, top), Offset(left + frameW, top + corner), stroke, StrokeCap.Round)
                // Bottom-left
                drawLine(bracketColor, Offset(left, top + frameH), Offset(left + corner, top + frameH), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left, top + frameH), Offset(left, top + frameH - corner), stroke, StrokeCap.Round)
                // Bottom-right
                drawLine(bracketColor, Offset(left + frameW, top + frameH), Offset(left + frameW - corner, top + frameH), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left + frameW, top + frameH), Offset(left + frameW, top + frameH - corner), stroke, StrokeCap.Round)
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    Text(
                        text = strings.guidedCaptureTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                        .testTag("guided_camera_close")
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = strings.close,
                        tint = Color.White
                    )
                }
            }

            // Live quality hint + bottom controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (followUpGhostBitmap != null) {
                    Text(
                        text = strings.guidedCaptureGhostHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        textAlign = TextAlign.Center
                    )
                }

                if (cameraError) {
                    Text(
                        text = strings.cameraUnavailable,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            onDismiss()
                            onFallbackSystemCamera()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("guided_camera_system_fallback")
                    ) {
                        Text(strings.guidedCaptureFallbackSystemBtn)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = bracketColor.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelLarge,
                            color = bracketColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("guided_camera_hint_pill")
                        )
                    }

                    if (!quality.isAcceptable) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = useAnyway,
                                onCheckedChange = { useAnyway = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Color.White,
                                    uncheckedColor = Color.White.copy(alpha = 0.7f),
                                    checkmarkColor = Color.Black
                                ),
                                modifier = Modifier.testTag("guided_camera_use_anyway")
                            )
                            Text(
                                text = strings.guidedCaptureUseAnyway,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onFallbackSystemCamera()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.guidedCaptureFallbackSystemBtn, color = Color.White.copy(alpha = 0.85f))
                        }

                        Button(
                            onClick = {
                                val capture = imageCapture ?: return@Button
                                isCapturing = true
                                captureToCacheUri(
                                    context = context,
                                    imageCapture = capture,
                                    executor = mainExecutor,
                                    onSuccess = { uri ->
                                        isCapturing = false
                                        onCapturedUri(uri)
                                    },
                                    onFailure = {
                                        isCapturing = false
                                        cameraError = true
                                    }
                                )
                            },
                            enabled = canCapture,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canCapture) Color.White else Color.Gray,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("guided_camera_shutter")
                        ) {
                            Icon(
                                imageVector = AppIcons.Camera,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.guidedCaptureShutterBtn,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun analyzeImageProxyYPlane(imageProxy: ImageProxy): PhotoQualityAssessment {
    val plane = imageProxy.planes.firstOrNull()
        ?: return PhotoQualityGate.classifyMetrics(128.0, 12.0, 0.2)
    val buffer = plane.buffer
    buffer.rewind()
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return PhotoQualityGate.assessYPlane(
        yBytes = bytes,
        width = imageProxy.width,
        height = imageProxy.height,
        rowStride = plane.rowStride
    )
}

private fun captureToCacheUri(
    context: Context,
    imageCapture: ImageCapture,
    executor: java.util.concurrent.Executor,
    onSuccess: (Uri) -> Unit,
    onFailure: () -> Unit
) {
    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
    val outFile = File(scanDir, "guided_capture_${System.currentTimeMillis()}.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
    imageCapture.takePicture(
        outputOptions,
        executor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                runCatching {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        outFile
                    )
                    onSuccess(uri)
                }.onFailure { onFailure() }
            }

            override fun onError(exception: ImageCaptureException) {
                Log.w("GuidedCamera", "Capture failed: ${exception.message}", exception)
                onFailure()
            }
        }
    )
}
