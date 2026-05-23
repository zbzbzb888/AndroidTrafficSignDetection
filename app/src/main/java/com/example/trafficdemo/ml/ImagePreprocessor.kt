package com.example.trafficdemo.ml

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import java.nio.FloatBuffer

object ImagePreprocessor {

    /**
     * Bitmap -> NCHW float32 buffer, with optional mean/std normalization.
     * Default: pixel / 255 (i.e. [0,1] range).
     */
    fun bitmapToFloatBufferNCHW(
        bitmap: Bitmap,
        mean: FloatArray = floatArrayOf(0f, 0f, 0f),
        std: FloatArray = floatArrayOf(1f, 1f, 1f),
    ): FloatBuffer {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val buffer = FloatBuffer.allocate(3 * h * w)
        for (c in 0..2) {
            for (pixel in pixels) {
                val raw = when (c) {
                    0 -> (pixel shr 16 and 0xFF) / 255f
                    1 -> (pixel shr 8 and 0xFF) / 255f
                    else -> (pixel and 0xFF) / 255f
                }
                buffer.put((raw - mean[c]) / std[c])
            }
        }
        buffer.rewind()
        return buffer
    }

    /** NCHW float buffer ([0,1] or arbitrary) -> ARGB Bitmap. */
    fun floatBufferNCHWToBitmap(
        data: FloatArray,
        width: Int,
        height: Int,
        clamp01: Boolean = true,
    ): Bitmap {
        val chSize = width * height
        val pixels = IntArray(chSize)
        for (i in 0 until chSize) {
            val r = data[i]
            val g = data[chSize + i]
            val b = data[2 * chSize + i]
            fun toInt(v: Float) =
                if (clamp01) (v.coerceIn(0f, 1f) * 255).toInt()
                else v.toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (toInt(r) shl 16) or (toInt(g) shl 8) or toInt(b)
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    data class LetterboxResult(
        val bitmap: Bitmap,
        val scale: Float,
        val padX: Int,
        val padY: Int,
    )

    /** Letterbox resize keeping aspect ratio, padding with [padValue] gray. */
    fun letterbox(src: Bitmap, targetSize: Int, padValue: Int = 114): LetterboxResult {
        val scale = minOf(targetSize.toFloat() / src.width, targetSize.toFloat() / src.height)
        val newW = (src.width * scale).toInt()
        val newH = (src.height * scale).toInt()
        val padX = (targetSize - newW) / 2
        val padY = (targetSize - newH) / 2

        val result = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.rgb(padValue, padValue, padValue))
        val scaled = Bitmap.createScaledBitmap(src, newW, newH, true)
        canvas.drawBitmap(scaled, padX.toFloat(), padY.toFloat(), null)
        if (scaled !== src) scaled.recycle()
        return LetterboxResult(result, scale, padX, padY)
    }
}
