package com.solstice.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.solstice.app.data.db.BodyScanEntity
import com.solstice.app.ui.components.MetricScoreBar
import com.solstice.app.ui.theme.LocalSolsticeColors
import com.solstice.app.viewmodel.SolsticeUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScanScreen(
    state: SolsticeUiState,
    isTablet: Boolean,
    onPhotoCaptured: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var selectedFocusArea by remember { mutableStateOf("FACE") }
    var useFrontCamera by remember { mutableStateOf(true) }
    var selectedScanId by remember { mutableStateOf<Long?>(null) }
    val activeScan = state.scans.find { it.id == selectedScanId } ?: state.scans.firstOrNull()

    if (isTablet) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CameraCapturePanel(
                hasCameraPermission = hasCameraPermission,
                useFrontCamera = useFrontCamera,
                selectedFocusArea = selectedFocusArea,
                isAnalyzing = state.isAnalyzingScan,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onFlipCamera = { useFrontCamera = !useFrontCamera },
                onSelectFocusArea = { selectedFocusArea = it },
                onPhotoCaptured = onPhotoCaptured,
                modifier = Modifier.weight(1f)
            )
            ScanAnalysisPanel(
                activeScan = activeScan,
                allScans = state.scans,
                onSelectScan = { selectedScanId = it.id },
                modifier = Modifier.weight(1f)
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CameraCapturePanel(
                    hasCameraPermission = hasCameraPermission,
                    useFrontCamera = useFrontCamera,
                    selectedFocusArea = selectedFocusArea,
                    isAnalyzing = state.isAnalyzingScan,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onFlipCamera = { useFrontCamera = !useFrontCamera },
                    onSelectFocusArea = { selectedFocusArea = it },
                    onPhotoCaptured = onPhotoCaptured,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                ScanAnalysisPanel(
                    activeScan = activeScan,
                    allScans = state.scans,
                    onSelectScan = { selectedScanId = it.id },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }
}

@Composable
private fun CameraCapturePanel(
    hasCameraPermission: Boolean,
    useFrontCamera: Boolean,
    selectedFocusArea: String,
    isAnalyzing: Boolean,
    onRequestPermission: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectFocusArea: (String) -> Unit,
    onPhotoCaptured: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalSolsticeColors.current
    val focusAreas = listOf("FACE", "POSTURE", "PHYSIQUE", "HAIR")
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(hasCameraPermission, useFrontCamera) {
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                imageCapture = capture
            }.onFailure { Log.e("SolsticeCamera", "Camera bind failed", it) }
        }, ContextCompat.getMainExecutor(context))
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Evolution Camera",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Nemotron 3.5 Super VL 120B · Scientific Tracking",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.looksGold
                    )
                }
                IconButton(onClick = onFlipCamera) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch front or rear camera",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Focus Area Selector Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(focusAreas) { area ->
                    FilterChip(
                        selected = selectedFocusArea == area,
                        onClick = { onSelectFocusArea(area) },
                        label = { Text(area) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // CameraX Preview Box with Golden Consistency Alignment Guide
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle golden posture & face symmetry guide overlay
                    val guideColor = ext.looksGold.copy(alpha = 0.65f)
                    val dashedStroke = remember {
                        Stroke(
                            width = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ovalW = size.width * 0.56f
                        val ovalH = size.height * 0.66f
                        drawOval(
                            color = guideColor,
                            topLeft = Offset((size.width - ovalW) / 2f, (size.height - ovalH) / 2f),
                            size = Size(ovalW, ovalH),
                            style = dashedStroke
                        )
                        // Horizon level line
                        drawLine(
                            color = guideColor.copy(alpha = 0.35f),
                            start = Offset(size.width * 0.15f, size.height * 0.5f),
                            end = Offset(size.width * 0.85f, size.height * 0.5f),
                            strokeWidth = 2f
                        )
                    }

                    // Top consistency cue badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Natural Light", "45 cm", "Eye-Level ±5°").forEach { badge ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.looksGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = ext.looksGold,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Enable camera for daily scientific skin, hair & posture tracking",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onRequestPermission, shape = CircleShape) {
                            Text("Grant Camera Permission")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    val capture = imageCapture ?: return@Button
                    val dir = File(context.filesDir, "scans").apply { mkdirs() }
                    val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                    capture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                onPhotoCaptured(file, selectedFocusArea)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                Log.e("SolsticeCamera", "Capture failed", exception)
                            }
                        }
                    )
                },
                enabled = hasCameraPermission && !isAnalyzing,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Analyzing with Nemotron VL...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Capture & Analyze $selectedFocusArea Scan")
                }
            }
        }
    }
}

@Composable
private fun ScanAnalysisPanel(
    activeScan: BodyScanEntity?,
    allScans: List<BodyScanEntity>,
    onSelectScan: (BodyScanEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalSolsticeColors.current
    val dateFmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Scientific Progress Report",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (activeScan == null) {
                Text(
                    text = "No daily scans yet. Capture your first natural-light photo to establish your baseline across 6 objective skin, fatigue, posture & vitality metrics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Composite Vitality",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${activeScan.compositeScore} / 100",
                            style = MaterialTheme.typography.displaySmall,
                            color = ext.looksGold
                        )
                        Text(
                            text = "${activeScan.focusArea} · ${dateFmt.format(Date(activeScan.timestampMs))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AsyncImage(
                        model = File(activeScan.photoPath),
                        contentDescription = "Captured scan thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                MetricScoreBar("Skin Clarity & Hydration", activeScan.skinClarity, ext.looksGold)
                MetricScoreBar("Under-Eye Circadian Vitality", activeScan.periorbitalVitality, ext.sleepViolet)
                MetricScoreBar("Posture & Symmetry", activeScan.facialSymmetryPosture, ext.healthMint)
                MetricScoreBar("Hair & Grooming Vitality", activeScan.groomingPresentation, ext.mindSky)
                MetricScoreBar("Complexion Perfusion", activeScan.colorVitality, ext.companionRose)
                MetricScoreBar("Stress Relaxation & Composure", activeScan.expressionComposure, ext.healthMint)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, ext.looksGold.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = ext.looksGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Data-Driven Insight (${activeScan.analyzedByModel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.looksGold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeScan.aiInsight,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (allScans.size > 1) {
                Text(
                    text = "Longitudinal Timeline (${allScans.size} scans)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(allScans) { scan ->
                        val selected = scan.id == activeScan?.id
                        Card(
                            modifier = Modifier
                                .width(112.dp)
                                .clickable { onSelectScan(scan) },
                            shape = RoundedCornerShape(16.dp),
                            border = if (selected) BorderStroke(2.dp, ext.looksGold) else null,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AsyncImage(
                                    model = File(scan.photoPath),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${scan.compositeScore}/100",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.looksGold
                                )
                                Text(
                                    text = dateFmt.format(Date(scan.timestampMs)).substringBefore(" ·"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
