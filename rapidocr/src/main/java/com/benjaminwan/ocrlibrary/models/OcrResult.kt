package com.benjaminwan.ocrlibrary.models

import android.graphics.Bitmap
import org.opencv.core.Point

data class OcrResult(
    val detResults: List<DetResult>,
    val clsResults: List<ClsResult>,
    val recResults: List<RecResult>,
    val detTime: Double,
    val clsTime: Double,
    val recTime: Double,
    val fullTime: Double,
    val boxImage: Bitmap,
    val text: String,
)

data class DetPoint(var x: Int, var y: Int) {
    fun toCvPoint() = Point(x.toDouble(), y.toDouble())
}

data class DetResult(
    val points: List<DetPoint> = listOf(),
    val score: Float,
)

data class ClsResult(
    val index: Int,
    val score: Float,
) {
    val indexDirection: String get() = if (index == 0) "↑" else "↓"
}

data class RecResult(
    val text: String,
    val charScores: List<Float>,
)


