package com.example.trafficdemo.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.example.trafficdemo.domain.PipelineMode
import com.example.trafficdemo.ml.DehazeRunner
import com.example.trafficdemo.ml.DetectRunner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(mode: PipelineMode, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var frame by remember { mutableStateOf<Bitmap?>(null) }
    var fps by remember { mutableStateOf("--") }
    var detCount by remember { mutableIntStateOf(0) }

    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { hasPerm = it }
    LaunchedEffect(Unit) { if (!hasPerm) permLauncher.launch(Manifest.permission.CAMERA) }

    val labels = remember {
        runCatching {
            ctx.assets.open("labels/traffic_signs.txt")
                .bufferedReader().readLines().filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    DisposableEffect(hasPerm) {
        if (!hasPerm) return@DisposableEffect onDispose {}

        val exec = Executors.newSingleThreadExecutor()
        val busy = AtomicBoolean(false)
        var fCount = 0
        var fStart = System.currentTimeMillis()

        val dehazeR = if (mode != PipelineMode.DETECT_ONLY) DehazeRunner(ctx) else null
        val detectR = if (mode != PipelineMode.DEHAZE_ONLY) DetectRunner(ctx, labels) else null

        val analysis = ImageAnalysis.Builder()
            .setTargetResolution(android.util.Size(640, 480))
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build().apply {
                setAnalyzer(exec) { proxy ->
                    if (busy.getAndSet(true)) { proxy.close(); return@setAnalyzer }
                    try {
                        val rot = proxy.imageInfo.rotationDegrees
                        var bmp = proxy.toBitmap()
                        proxy.close()
                        if (rot != 0) {
                            val m = Matrix().apply { postRotate(rot.toFloat()) }
                            val r = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                            if (r !== bmp) bmp.recycle()
                            bmp = r
                        }
                        val result: Bitmap = when (mode) {
                            PipelineMode.DEHAZE_ONLY -> {
                                detCount = 0
                                dehazeR!!.run(bmp)
                            }
                            PipelineMode.DETECT_ONLY -> {
                                val dr = detectR!!.run(bmp)
                                detCount = dr.detections.size
                                dr.overlayBitmap
                            }
                            PipelineMode.DEHAZE_AND_DETECT -> {
                                val dh = dehazeR!!.run(bmp)
                                val dr = detectR!!.run(dh)
                                detCount = dr.detections.size
                                dr.overlayBitmap
                            }
                        }
                        frame = result
                        fCount++
                        val now = System.currentTimeMillis()
                        if (now - fStart >= 1000) {
                            fps = "%.1f".format(fCount * 1000f / (now - fStart))
                            fCount = 0; fStart = now
                        }
                    } catch (_: Exception) {
                        runCatching { proxy.close() }
                    } finally {
                        busy.set(false)
                    }
                }
            }

        val cpf = ProcessCameraProvider.getInstance(ctx)
        cpf.addListener({
            runCatching {
                val cp = cpf.get()
                cp.unbindAll()
                cp.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
            }
        }, ContextCompat.getMainExecutor(ctx))

        onDispose {
            runCatching { cpf.get().unbindAll() }
            exec.shutdown()
            dehazeR?.close()
            detectR?.close()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${mode.title} · 实时") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.6f),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            frame?.let { bmp ->
                Image(
                    bmp.asImageBitmap(), null,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } ?: CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)

            Surface(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Color.Black.copy(alpha = 0.6f),
            ) {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("FPS: $fps", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    if (mode != PipelineMode.DEHAZE_ONLY) {
                        Text(
                            "检测: $detCount",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
