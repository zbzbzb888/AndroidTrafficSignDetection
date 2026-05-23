package com.example.trafficdemo.domain

enum class PipelineMode(val title: String, val description: String) {
    DEHAZE_ONLY("仅去雾", "对图像进行去雾处理"),
    DETECT_ONLY("仅检测", "直接检测交通标志"),
    DEHAZE_AND_DETECT("去雾 + 检测", "先去雾再检测交通标志"),
}

data class Detection(
    val classId: Int,
    val className: String,
    val confidence: Float,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)
