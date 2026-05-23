package com.example.trafficdemo.ml

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.trafficdemo.domain.Detection

object OverlayDrawer {

    private val PALETTE = intArrayOf(
        0xFF4DD0E1.toInt(), 0xFFFF7043.toInt(), 0xFF66BB6A.toInt(),
        0xFFFFCA28.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt(),
        0xFFEF5350.toInt(), 0xFF42A5F5.toInt(), 0xFFFFA726.toInt(),
        0xFF8D6E63.toInt(),
    )

    fun draw(original: Bitmap, detections: List<Detection>): Bitmap {
        val bmp = original.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bmp)
        val stroke = maxOf(2f, bmp.width / 200f)

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        val bgPaint = Paint().apply { style = Paint.Style.FILL }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = maxOf(14f, bmp.width / 30f)
            typeface = Typeface.DEFAULT_BOLD
        }

        for (det in detections) {
            val color = PALETTE[det.classId % PALETTE.size]
            boxPaint.color = color
            bgPaint.color = color

            canvas.drawRect(det.x1, det.y1, det.x2, det.y2, boxPaint)

            val label = "${det.className} ${"%.0f".format(det.confidence * 100)}%"
            val bounds = Rect()
            txtPaint.getTextBounds(label, 0, label.length, bounds)

            val ty = if (det.y1 - bounds.height() - 8 > 0) det.y1 else det.y2 + bounds.height() + 8
            canvas.drawRect(
                det.x1, ty - bounds.height() - 4f,
                det.x1 + bounds.width() + 8f, ty + 4f,
                bgPaint,
            )
            canvas.drawText(label, det.x1 + 4f, ty, txtPaint)
        }
        return bmp
    }
}
