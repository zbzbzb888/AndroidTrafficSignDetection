package com.example.trafficdemo.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.trafficdemo.domain.Detection
import com.example.trafficdemo.domain.PipelineMode
import com.example.trafficdemo.ml.DehazeRunner
import com.example.trafficdemo.ml.DetectRunner
import com.example.trafficdemo.ml.OrtSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.FileNotFoundException

class InferenceViewModel(application: Application) : AndroidViewModel(application) {

    private val labels: List<String> by lazy {
        runCatching {
            getApplication<Application>().assets
                .open("labels/traffic_signs.txt")
                .bufferedReader()
                .readLines()
                .filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private val _original = MutableStateFlow<Bitmap?>(null)
    val original: StateFlow<Bitmap?> = _original.asStateFlow()

    private val _dehazed = MutableStateFlow<Bitmap?>(null)
    val dehazed: StateFlow<Bitmap?> = _dehazed.asStateFlow()

    private val _detected = MutableStateFlow<Bitmap?>(null)
    val detected: StateFlow<Bitmap?> = _detected.asStateFlow()

    private val _detections = MutableStateFlow<List<Detection>>(emptyList())
    val detections: StateFlow<List<Detection>> = _detections.asStateFlow()

    private val _processing = MutableStateFlow(false)
    val processing: StateFlow<Boolean> = _processing.asStateFlow()

    private val _timeMs = MutableStateFlow(0L)
    val timeMs: StateFlow<Long> = _timeMs.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var dehazeRunner: DehazeRunner? = null
    private var detectRunner: DetectRunner? = null

    private fun dehaze(): DehazeRunner =
        dehazeRunner ?: DehazeRunner(getApplication()).also { dehazeRunner = it }

    private fun detect(): DetectRunner =
        detectRunner ?: DetectRunner(getApplication(), labels).also { detectRunner = it }

    fun setImage(bitmap: Bitmap) {
        _original.value = bitmap
        _dehazed.value = null
        _detected.value = null
        _detections.value = emptyList()
        _timeMs.value = 0L
        _error.value = null
    }

    fun runInference(mode: PipelineMode) {
        val bmp = _original.value ?: return
        if (_processing.value) return
        _processing.value = true
        _error.value = null
        _dehazed.value = null
        _detected.value = null
        _detections.value = emptyList()

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val t0 = System.currentTimeMillis()
                when (mode) {
                    PipelineMode.DEHAZE_ONLY -> {
                        _dehazed.value = dehaze().run(bmp)
                    }
                    PipelineMode.DETECT_ONLY -> {
                        val r = detect().run(bmp)
                        _detections.value = r.detections
                        _detected.value = r.overlayBitmap
                    }
                    PipelineMode.DEHAZE_AND_DETECT -> {
                        val dh = dehaze().run(bmp)
                        _dehazed.value = dh
                        val r = detect().run(dh)
                        _detections.value = r.detections
                        _detected.value = r.overlayBitmap
                    }
                }
                _timeMs.value = System.currentTimeMillis() - t0
            } catch (e: FileNotFoundException) {
                _error.value = "模型文件未找到，请将 ONNX 模型放入 app/src/main/assets/models/"
            } catch (e: Exception) {
                _error.value = "推理失败: ${e.message}"
            } finally {
                _processing.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        dehazeRunner?.close()
        detectRunner?.close()
        OrtSessionManager.release()
    }
}
