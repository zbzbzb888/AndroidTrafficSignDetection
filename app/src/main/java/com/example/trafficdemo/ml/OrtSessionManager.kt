package com.example.trafficdemo.ml

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.File

object OrtSessionManager {

    private var env: OrtEnvironment? = null
    private val sessions = mutableMapOf<String, OrtSession>()

    fun getEnvironment(): OrtEnvironment =
        env ?: OrtEnvironment.getEnvironment().also { env = it }

    fun getSession(context: Context, modelName: String): OrtSession =
        sessions.getOrPut(modelName) {
            val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
            val modelFile = File(modelsDir, modelName)
            if (!modelFile.exists()) {
                context.assets.open("models/$modelName").use { src ->
                    modelFile.outputStream().use { dst -> src.copyTo(dst) }
                }
            }
            copyCompanionDataFiles(context, modelsDir, modelName)
            val opts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(
                    Runtime.getRuntime().availableProcessors().coerceAtMost(4)
                )
            }
            getEnvironment().createSession(modelFile.absolutePath, opts)
        }

    /**
     * ONNX models with external data store weights in companion files
     * (e.g. detection.data or detection.onnx.data).  Copy them alongside
     * the .onnx so ORT can resolve them at the same path.
     */
    private fun copyCompanionDataFiles(context: Context, destDir: File, modelName: String) {
        val baseName = modelName.removeSuffix(".onnx")
        val candidates = listOf("$baseName.data", "$modelName.data")
        for (name in candidates) {
            val destFile = File(destDir, name)
            if (destFile.exists()) continue
            runCatching {
                context.assets.open("models/$name").use { src ->
                    destFile.outputStream().use { dst -> src.copyTo(dst) }
                }
            }
        }
    }

    fun release() {
        sessions.values.forEach { runCatching { it.close() } }
        sessions.clear()
        env?.let { runCatching { it.close() } }
        env = null
    }
}
