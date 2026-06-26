package com.winkit.app.ui.record

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.winkit.app.data.GestureRepository
import com.winkit.app.detection.CameraPipeline
import com.winkit.app.detection.DetectedWinkHelper
import com.winkit.app.detection.DetectionEngine
import com.winkit.app.detection.FaceFrame
import com.winkit.app.detection.GestureRecorder
import com.winkit.app.model.GestureType
import com.winkit.app.model.WinkSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

private enum class RecordPhase {
    NAME,
    CALIBRATING,
    RECORDING,
    SAVING,
    DONE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordGestureScreen(
    repository: GestureRepository,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var gestureType by remember { mutableStateOf(GestureType.FACE) }
    var phase by remember { mutableStateOf(RecordPhase.NAME) }
    var statusText by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }

    val handTakes = remember { mutableStateListOf<List<FloatArray>>() }
    val baselineFrames = remember { mutableStateListOf<FaceFrame>() }
    val winkSamples = remember { mutableStateListOf<WinkSample>() }
    val currentHandFrames = remember { mutableStateListOf<FloatArray>() }

    val engine = remember { DetectionEngine(context) }
    val winkHelper = remember { DetectedWinkHelper() }
    var recordingActive by remember { mutableStateOf(false) }

    val hasCamera = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    val framePipeline = remember {
        CameraPipeline(onFrame = { bitmap, rotation ->
            if (!recordingActive) return@CameraPipeline
            val (face, hand) = engine.processFrame(bitmap, rotation)
            when (phase) {
                RecordPhase.CALIBRATING -> face?.let { baselineFrames.add(it) }
                RecordPhase.RECORDING -> {
                    when (gestureType) {
                        GestureType.HAND -> hand?.let { currentHandFrames.add(it) }
                        GestureType.FACE -> face?.let { frame ->
                            winkHelper.detect(frame)?.let { winkSamples.add(it) }
                        }
                    }
                }
                else -> Unit
            }
        })
    }

    DisposableEffect(hasCamera) {
        onDispose {
            recordingActive = false
            framePipeline.shutdown()
            engine.close()
        }
    }

    fun saveGesture(scope: CoroutineScope) {
        scope.launch {
            phase = RecordPhase.SAVING
            recordingActive = false
            statusText = "Saving..."
            val profile = when (gestureType) {
                GestureType.HAND -> GestureRecorder.buildHandProfile(handTakes.toList())
                GestureType.FACE -> GestureRecorder.buildFaceProfile(
                    GestureRecorder.baselineFromFrames(baselineFrames),
                    winkSamples.toList()
                )
            }
            repository.saveGesture(name, gestureType, profile)
            phase = RecordPhase.DONE
            statusText = "Gesture saved!"
        }
    }

    fun startRecording(scope: CoroutineScope) {
        scope.launch {
            phase = RecordPhase.RECORDING
            when (gestureType) {
                GestureType.HAND -> {
                    handTakes.clear()
                    repeat(GestureRecorder.SAMPLE_COUNT) { take ->
                        currentHandFrames.clear()
                        statusText = "Hold hand pose ${take + 1}/${GestureRecorder.SAMPLE_COUNT}"
                        progress = 0f
                        repeat(40) {
                            delay(100)
                            progress = (it + 1) / 40f
                        }
                        handTakes.add(currentHandFrames.toList())
                    }
                    saveGesture(scope)
                }
                GestureType.FACE -> {
                    winkSamples.clear()
                    winkHelper.reset()
                    statusText = "Wink ${GestureRecorder.SAMPLE_COUNT} times..."
                    progress = 0f
                    var waited = 0
                    while (winkSamples.size < GestureRecorder.SAMPLE_COUNT && waited < 400) {
                        delay(100)
                        waited++
                        progress = winkSamples.size.toFloat() / GestureRecorder.SAMPLE_COUNT
                    }
                    if (winkSamples.size >= 3) {
                        saveGesture(scope)
                    } else {
                        statusText = "Not enough winks detected. Tap Start again."
                        phase = RecordPhase.NAME
                        recordingActive = false
                    }
                }
            }
        }
    }

    fun startCalibration(scope: CoroutineScope) {
        scope.launch {
            phase = RecordPhase.CALIBRATING
            recordingActive = true
            baselineFrames.clear()
            statusText = "Keep eyes open..."
            progress = 0f
            repeat(30) {
                delay(100)
                progress = (it + 1) / 30f
            }
            startRecording(scope)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Record gesture") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (hasCamera && phase != RecordPhase.NAME) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraExecutor = Executors.newSingleThreadExecutor()
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { it.setAnalyzer(cameraExecutor, framePipeline.analyzer) }
                            val selector = CameraSelector.Builder()
                                .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                                .build()
                            try {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                            } catch (_: Exception) {
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (phase) {
                    RecordPhase.NAME -> {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Gesture name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = gestureType == GestureType.FACE,
                                onClick = { gestureType = GestureType.FACE },
                                label = { Text("Face / Wink") }
                            )
                            FilterChip(
                                selected = gestureType == GestureType.HAND,
                                onClick = { gestureType = GestureType.HAND },
                                label = { Text("Hand pose") }
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (name.isBlank()) return@Button
                                recordingActive = true
                                if (gestureType == GestureType.FACE) startCalibration(scope)
                                else startRecording(scope)
                            },
                            enabled = name.isNotBlank() && hasCamera,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start recording") }
                        if (!hasCamera) {
                            Text("Camera permission required", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    RecordPhase.DONE -> {
                        Text(statusText, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                    else -> {
                        Text(statusText, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        if (phase == RecordPhase.SAVING) {
                            Spacer(modifier = Modifier.height(8.dp))
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
