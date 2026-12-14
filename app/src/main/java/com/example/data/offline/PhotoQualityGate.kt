package com.example.data.offline

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

enum class CaptureQualityHint {
    READY,
    MORE_LIGHT,
    MOVE_CLOSER,
    HOLD_STEADY
}

data class PhotoQualityAssessment(
    val hint: CaptureQualityHint,
    val isAcceptable: Boolean,
    val lumaMean: Double,
    val sharpnessScore: Double,
    val subjectSpreadRatio: Double
)

object PhotoQualityGate {
    private const val MIN_ACCEPTABLE_LUMA = 52.0
    private const val MIN_ACCEPTABLE_SHARPNESS = 6.5
    private const val MIN_ACCEPTABLE_EDGE_SPREAD = 0.06

    fun assessYPlane(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int = width
    ): PhotoQualityAssessment {
        if (width < 16 || height < 16 || yBytes.isEmpty()) {
            return PhotoQualityAssessment(
                hint = CaptureQualityHint.READY,
                isAcceptable = true,
                lumaMean = 128.0,
                sharpnessScore = 16.0,
                subjectSpreadRatio = 0.25
            )
        }

        val stepX = maxOf(1, width / 64)
        val stepY = maxOf(1, height / 64)

        var lumaSum = 0L
        var sampleCount = 0
        var gradientSum = 0L
        var gradientCount = 0
        var centerDetailHits = 0
        var centerTotal = 0

        val centerXMin = width / 5
        val centerXMax = (width * 4) / 5
        val centerYMin = height / 5
        val centerYMax = (height * 4) / 5

        var y = stepY
        while (y < height - stepY) {
            val rowOffset = y * rowStride
            val prevRowOffset = (y - stepY) * rowStride
            var x = stepX
            while (x < width - stepX) {
                val idx = rowOffset + x
                if (idx >= yBytes.size || idx - stepX < 0 || prevRowOffset + x >= yBytes.size) {
                    x += stepX
                    continue
                }
                val luma = yBytes[idx].toInt() and 0xFF
                val leftLuma = yBytes[idx - stepX].toInt() and 0xFF
                val topLuma = yBytes[prevRowOffset + x].toInt() and 0xFF
                val grad = (abs(luma - leftLuma) + abs(luma - topLuma)) / 2

                lumaSum += luma
                sampleCount++
                gradientSum += grad
                gradientCount++

                if (x in centerXMin..centerXMax && y in centerYMin..centerYMax) {
                    centerTotal++
                    if (grad >= 10) centerDetailHits++
                }
                x += stepX
            }
            y += stepY
        }

        val meanLuma = if (sampleCount > 0) lumaSum.toDouble() / sampleCount else 128.0
        val sharpness = if (gradientCount > 0) gradientSum.toDouble() / gradientCount else 0.0
        val spread = if (centerTotal > 0) centerDetailHits.toDouble() / centerTotal else 0.0

        return classifyMetrics(
            meanLuma = meanLuma,
            sharpness = sharpness,
            spread = spread
        )
    }

    fun assessBitmap(bitmap: Bitmap): PhotoQualityAssessment {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 16 || h < 16) {
            return PhotoQualityAssessment(
                hint = CaptureQualityHint.READY,
                isAcceptable = true,
                lumaMean = 128.0,
                sharpnessScore = 16.0,
                subjectSpreadRatio = 0.25
            )
        }
        val scaledW = minOf(96, w)
        val scaledH = minOf(96, h)
        val probe = if (w > scaledW || h > scaledH) {
            Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
        } else {
            bitmap
        }
        val yBytes = ByteArray(probe.width * probe.height)
        for (py in 0 until probe.height) {
            for (px in 0 until probe.width) {
                val pixel = probe.getPixel(px, py)
                val luma = ((Color.red(pixel) * 299) + (Color.green(pixel) * 587) + (Color.blue(pixel) * 114)) / 1000
                yBytes[py * probe.width + px] = luma.coerceIn(0, 255).toByte()
            }
        }
        if (probe !== bitmap) {
            probe.recycle()
        }
        return assessYPlane(yBytes, probe.width, probe.height, probe.width)
    }

    internal fun classifyMetrics(
        meanLuma: Double,
        sharpness: Double,
        spread: Double
    ): PhotoQualityAssessment {
        val hint = when {
            meanLuma < MIN_ACCEPTABLE_LUMA -> CaptureQualityHint.MORE_LIGHT
            sharpness < MIN_ACCEPTABLE_SHARPNESS -> CaptureQualityHint.HOLD_STEADY
            spread < MIN_ACCEPTABLE_EDGE_SPREAD -> CaptureQualityHint.MOVE_CLOSER
            else -> CaptureQualityHint.READY
        }
        return PhotoQualityAssessment(
            hint = hint,
            isAcceptable = hint == CaptureQualityHint.READY,
            lumaMean = meanLuma,
            sharpnessScore = sharpness,
            subjectSpreadRatio = spread
        )
    }
}
