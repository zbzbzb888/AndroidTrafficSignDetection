package com.example.trafficdemo.ml

import ai.onnxruntime.OnnxTensor
import android.content.Context
import android.graphics.Bitmap
import com.example.trafficdemo.domain.Detection
import java.io.Closeable

class DetectRunner(
    context: Context,
    private val labels: List<String>,
) : Closeable {

    companion object {
        private const val MODEL_NAME = "detection.onnx"
        const val INPUT_SIZE = 1024
        const val CONF_THRESHOLD = 0.25f
        const val IOU_THRESHOLD = 0.45f
        val MEAN = floatArrayOf(0f, 0f, 0f)
        val STD = floatArrayOf(1f, 1f, 1f)
    }

    data class Result(val detections: List<Detection>, val overlayBitmap: Bitmap)

    private val session = OrtSessionManager.getSession(context, MODEL_NAME)

    fun run(bitmap: Bitmap): Result {
        val resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
        val inputBuffer = ImagePreprocessor.bitmapToFloatBufferNCHW(resized, MEAN, STD)

        val env = OrtSessionManager.getEnvironment()
        val shape = longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        val inputName = session.inputNames.first()
        val tensor = OnnxTensor.createTensor(env, inputBuffer, shape)

        val outputs = session.run(mapOf(inputName to tensor))
        val outputTensor = outputs.get(0) as OnnxTensor
        val outputShape = outputTensor.info.shape

        val buf = outputTensor.floatBuffer
        val outputData = FloatArray(buf.remaining())
        buf.get(outputData)

        tensor.close()
        outputs.close()
        if (resized !== bitmap) resized.recycle()

        val detections = DetectPostprocessor.processRTDETR(
            outputData, outputShape,
            bitmap.width, bitmap.height,
            labels, CONF_THRESHOLD,
        )
        val overlay = OverlayDrawer.draw(bitmap, detections)
        return Result(detections, overlay)
    }

    override fun close() { /* session released via OrtSessionManager */ }
}
