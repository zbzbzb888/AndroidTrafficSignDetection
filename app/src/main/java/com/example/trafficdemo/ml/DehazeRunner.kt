package com.example.trafficdemo.ml

import ai.onnxruntime.OnnxTensor
import android.content.Context
import android.graphics.Bitmap
import java.io.Closeable

class DehazeRunner(context: Context) : Closeable {

    companion object {
        private const val MODEL_NAME = "dehaze_net.onnx"
    }

    private val session = OrtSessionManager.getSession(context, MODEL_NAME)

    fun run(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val inputBuffer = ImagePreprocessor.bitmapToFloatBufferNCHW(bitmap)

        val env = OrtSessionManager.getEnvironment()
        val shape = longArrayOf(1, 3, h.toLong(), w.toLong())
        val inputName = session.inputNames.first()
        val tensor = OnnxTensor.createTensor(env, inputBuffer, shape)

        val results = session.run(mapOf(inputName to tensor))
        val outputTensor = results.get(0) as OnnxTensor
        val srcBuf = outputTensor.floatBuffer
        val outputData = FloatArray(srcBuf.remaining())
        srcBuf.get(outputData)

        tensor.close()
        results.close()

        return ImagePreprocessor.floatBufferNCHWToBitmap(outputData, w, h)
    }

    override fun close() { /* session released via OrtSessionManager */ }
}
