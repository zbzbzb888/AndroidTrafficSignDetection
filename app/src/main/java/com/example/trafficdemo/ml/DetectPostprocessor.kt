package com.example.trafficdemo.ml

import com.example.trafficdemo.domain.Detection

object DetectPostprocessor {

    /**
     * RT-DETR output: [1, numQueries, 4+nc].
     * First 4 values = xywh normalised [0,1]; remaining nc = sigmoid class scores.
     * No NMS needed — Transformer set prediction.
     * Coordinates are mapped to original image pixels via origW / origH
     * (preprocessing uses scaleFill, i.e. stretch, not letterbox).
     */
    fun processRTDETR(
        data: FloatArray,
        shape: LongArray,
        origW: Int,
        origH: Int,
        labels: List<String>,
        confThreshold: Float,
    ): List<Detection> {
        val numQueries = shape[1].toInt()
        val features = shape[2].toInt()
        val nc = features - 4

        val out = mutableListOf<Detection>()
        for (q in 0 until numQueries) {
            val off = q * features
            val cx = data[off + 0]
            val cy = data[off + 1]
            val w  = data[off + 2]
            val h  = data[off + 3]

            var maxS = 0f; var maxC = 0
            for (c in 0 until nc) {
                val s = data[off + 4 + c]
                if (s > maxS) { maxS = s; maxC = c }
            }
            if (maxS < confThreshold) continue

            out += Detection(
                maxC, labels.getOrElse(maxC) { "class_$maxC" }, maxS,
                ((cx - w / 2) * origW).coerceIn(0f, origW.toFloat()),
                ((cy - h / 2) * origH).coerceIn(0f, origH.toFloat()),
                ((cx + w / 2) * origW).coerceIn(0f, origW.toFloat()),
                ((cy + h / 2) * origH).coerceIn(0f, origH.toFloat()),
            )
        }
        return out
    }

    /**
     * YOLO-style decoder (kept for compatibility).
     */
    fun process(
        data: FloatArray,
        shape: LongArray,
        scale: Float,
        padX: Int,
        padY: Int,
        origW: Int,
        origH: Int,
        labels: List<String>,
        confThreshold: Float,
        iouThreshold: Float,
    ): List<Detection> {
        val dim1 = shape[1].toInt()
        val dim2 = shape[2].toInt()

        val raw = if (dim1 < dim2)
            decodeV8(data, dim1, dim2, labels, confThreshold)
        else
            decodeV5(data, dim1, dim2, labels, confThreshold)

        return nms(raw, iouThreshold).map { d ->
            d.copy(
                x1 = ((d.x1 - padX) / scale).coerceIn(0f, origW.toFloat()),
                y1 = ((d.y1 - padY) / scale).coerceIn(0f, origH.toFloat()),
                x2 = ((d.x2 - padX) / scale).coerceIn(0f, origW.toFloat()),
                y2 = ((d.y2 - padY) / scale).coerceIn(0f, origH.toFloat()),
            )
        }
    }

    /* ---- YOLOv8: [1, features, boxes] ---- */
    private fun decodeV8(
        data: FloatArray, features: Int, numBoxes: Int,
        labels: List<String>, conf: Float,
    ): List<Detection> {
        val nc = features - 4
        val out = mutableListOf<Detection>()
        for (i in 0 until numBoxes) {
            val cx = data[0 * numBoxes + i]
            val cy = data[1 * numBoxes + i]
            val w = data[2 * numBoxes + i]
            val h = data[3 * numBoxes + i]

            var maxS = 0f; var maxC = 0
            for (c in 0 until nc) {
                val s = data[(4 + c) * numBoxes + i]
                if (s > maxS) { maxS = s; maxC = c }
            }
            if (maxS < conf) continue
            out += Detection(
                maxC, labels.getOrElse(maxC) { "class_$maxC" }, maxS,
                cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2,
            )
        }
        return out
    }

    /* ---- YOLOv5: [1, boxes, features] ---- */
    private fun decodeV5(
        data: FloatArray, numBoxes: Int, features: Int,
        labels: List<String>, conf: Float,
    ): List<Detection> {
        val nc = features - 5
        val out = mutableListOf<Detection>()
        for (i in 0 until numBoxes) {
            val off = i * features
            val obj = data[off + 4]
            if (obj < conf) continue

            val cx = data[off]; val cy = data[off + 1]
            val w = data[off + 2]; val h = data[off + 3]

            var maxS = 0f; var maxC = 0
            for (c in 0 until nc) {
                val s = data[off + 5 + c]
                if (s > maxS) { maxS = s; maxC = c }
            }
            val score = obj * maxS
            if (score < conf) continue
            out += Detection(
                maxC, labels.getOrElse(maxC) { "class_$maxC" }, score,
                cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2,
            )
        }
        return out
    }

    /* ---- class-agnostic NMS ---- */
    private fun nms(dets: List<Detection>, iouThresh: Float): List<Detection> {
        val sorted = dets.sortedByDescending { it.confidence }.toMutableList()
        val keep = mutableListOf<Detection>()
        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            keep += best
            sorted.removeAll { iou(best, it) > iouThresh }
        }
        return keep
    }

    private fun iou(a: Detection, b: Detection): Float {
        val ix1 = maxOf(a.x1, b.x1); val iy1 = maxOf(a.y1, b.y1)
        val ix2 = minOf(a.x2, b.x2); val iy2 = minOf(a.y2, b.y2)
        val inter = maxOf(0f, ix2 - ix1) * maxOf(0f, iy2 - iy1)
        val union = (a.x2 - a.x1) * (a.y2 - a.y1) + (b.x2 - b.x1) * (b.y2 - b.y1) - inter
        return if (union > 0f) inter / union else 0f
    }
}
