package com.example.data.offline

import android.graphics.Bitmap
import com.example.data.model.ImageIssue
import kotlin.math.max
import kotlin.math.roundToInt

enum class ImageQualityStatus {
    OK,
    FAIR,
    POOR
}

enum class ImageQualityHint {
    TOO_BLURRY,
    TOO_DARK,
    TOO_BRIGHT,
    TOO_FAR,
    NOT_A_PLANT
}

data class ImageQualityConfig(
    val targetLongEdgePx: Int = 256,
    val blurMin: Double = 120.0,
    val blurFairMin: Double = 200.0,
    val meanLumaMin: Double = 42.0,
    val meanLumaMax: Double = 218.0,
    val darkPixelShareMax: Double = 0.45,
    val brightPixelShareMax: Double = 0.45,
    val centerFraction: Double = 0.60,
    val plantMin: Double = 0.12,
    val plantFairMin: Double = 0.24,
    val notPlantMax: Double = 0.03
)

data class QualityMetrics(
    val analyzedWidth: Int,
    val analyzedHeight: Int,
    val laplacianVariance: Double,
    val meanLuma: Double,
    val darkPixelShare: Double,
    val brightPixelShare: Double,
    val centerPlantRatio: Double
)

data class QualityResult(
    val status: ImageQualityStatus,
    val hints: List<ImageQualityHint>,
    val metrics: QualityMetrics
) {
    fun toPrimaryImageIssue(): ImageIssue = when {
        ImageQualityHint.NOT_A_PLANT in hints -> ImageIssue.NOT_A_PLANT
        ImageQualityHint.TOO_DARK in hints -> ImageIssue.TOO_DARK
        ImageQualityHint.TOO_BRIGHT in hints -> ImageIssue.GLARE
        ImageQualityHint.TOO_BLURRY in hints -> ImageIssue.TOO_BLURRY
        ImageQualityHint.TOO_FAR in hints -> ImageIssue.TOO_FAR
        else -> ImageIssue.NONE
    }
}

/**
 * Pure-Kotlin image quality gate evaluating:
 * - Downscale to a 256 px long edge (aspect-preserved)
 * - Blur via 3x3 Laplacian variance (< blur_min -> TOO_BLURRY)
 * - Exposure via mean luma and share of pixels < 20 or > 235 (TOO_DARK / TOO_BRIGHT)
 * - Subject presence via OfflineCropAnalyzer HSV plant pixel ratio in the center 60% (TOO_FAR / NOT_A_PLANT)
 */
object ImageQualityAnalyzer {

    fun analyzeBitmap(
        bitmap: Bitmap,
        config: ImageQualityConfig = ImageQualityConfig()
    ): QualityResult {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return analyzePixels(
            rgbPixels = pixels,
            width = w,
            height = h,
            config = config
        )
    }

    fun analyzePixels(
        rgbPixels: IntArray,
        width: Int,
        height: Int,
        config: ImageQualityConfig = ImageQualityConfig()
    ): QualityResult {
        require(width > 0 && height > 0) { "Image dimensions must be positive." }
        require(rgbPixels.size >= width * height) { "Pixel array smaller than width * height." }

        val (scaledPixels, outW, outH) = downscaleToLongEdge(
            rgbPixels = rgbPixels,
            width = width,
            height = height,
            targetLongEdge = config.targetLongEdgePx.coerceIn(32, 1024)
        )

        val n = outW * outH
        val luma = DoubleArray(n)
        var lumaSum = 0.0
        var darkCount = 0
        var brightCount = 0

        for (i in 0 until n) {
            val argb = scaledPixels[i]
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            val y = 0.299 * r + 0.587 * g + 0.114 * b
            luma[i] = y
            lumaSum += y
            if (y < 20.0) darkCount++
            if (y > 235.0) brightCount++
        }

        val meanLuma = lumaSum / n.toDouble()
        val darkShare = darkCount.toDouble() / n.toDouble()
        val brightShare = brightCount.toDouble() / n.toDouble()
        val laplacianVariance = computeLaplacianVariance(luma, outW, outH)

        // Subject: plant-colored pixel ratio in the center 60% box using OfflineCropAnalyzer HSV rules
        val frac = config.centerFraction.coerceIn(0.2, 1.0)
        val marginX = ((1.0 - frac) * 0.5 * outW).roundToInt().coerceIn(0, (outW - 1) / 2)
        val marginY = ((1.0 - frac) * 0.5 * outH).roundToInt().coerceIn(0, (outH - 1) / 2)
        val startX = marginX
        val endX = (outW - marginX).coerceAtLeast(startX + 1)
        val startY = marginY
        val endY = (outH - marginY).coerceAtLeast(startY + 1)

        val hsv = FloatArray(3)
        var centerTotal = 0
        var centerPlant = 0
        for (y in startY until endY) {
            val rowOffset = y * outW
            for (x in startX until endX) {
                OfflineCropAnalyzer.rgbToHsv(scaledPixels[rowOffset + x], hsv)
                if (OfflineCropAnalyzer.isPlantColoredHsv(hsv[0], hsv[1], hsv[2])) {
                    centerPlant++
                }
                centerTotal++
            }
        }
        val centerPlantRatio = if (centerTotal > 0) centerPlant.toDouble() / centerTotal else 0.0

        val hints = mutableListOf<ImageQualityHint>()
        if (meanLuma < config.meanLumaMin || darkShare > config.darkPixelShareMax) {
            hints.add(ImageQualityHint.TOO_DARK)
        }
        if (meanLuma > config.meanLumaMax || brightShare > config.brightPixelShareMax) {
            hints.add(ImageQualityHint.TOO_BRIGHT)
        }
        if (laplacianVariance < config.blurMin) {
            hints.add(ImageQualityHint.TOO_BLURRY)
        }
        if (centerPlantRatio < config.notPlantMax) {
            hints.add(ImageQualityHint.NOT_A_PLANT)
        } else if (centerPlantRatio < config.plantMin) {
            hints.add(ImageQualityHint.TOO_FAR)
        }

        val status = when {
            hints.isNotEmpty() -> ImageQualityStatus.POOR
            laplacianVariance < config.blurFairMin || centerPlantRatio < config.plantFairMin ->
                ImageQualityStatus.FAIR
            else -> ImageQualityStatus.OK
        }

        return QualityResult(
            status = status,
            hints = hints,
            metrics = QualityMetrics(
                analyzedWidth = outW,
                analyzedHeight = outH,
                laplacianVariance = laplacianVariance,
                meanLuma = meanLuma,
                darkPixelShare = darkShare,
                brightPixelShare = brightShare,
                centerPlantRatio = centerPlantRatio
            )
        )
    }

    internal fun downscaleToLongEdge(
        rgbPixels: IntArray,
        width: Int,
        height: Int,
        targetLongEdge: Int
    ): Triple<IntArray, Int, Int> {
        val longEdge = max(width, height)
        if (longEdge <= targetLongEdge) {
            val copy = if (rgbPixels.size == width * height) {
                rgbPixels
            } else {
                rgbPixels.copyOf(width * height)
            }
            return Triple(copy, width, height)
        }

        val scale = targetLongEdge.toDouble() / longEdge.toDouble()
        val outW = (width * scale).roundToInt().coerceAtLeast(3)
        val outH = (height * scale).roundToInt().coerceAtLeast(3)
        val out = IntArray(outW * outH)

        for (y in 0 until outH) {
            val srcY = ((y + 0.5) * height / outH - 0.5).coerceIn(0.0, (height - 1).toDouble())
            val y0 = srcY.toInt()
            val y1 = (y0 + 1).coerceAtMost(height - 1)
            val fy = srcY - y0
            val oneMinusFy = 1.0 - fy

            for (x in 0 until outW) {
                val srcX = ((x + 0.5) * width / outW - 0.5).coerceIn(0.0, (width - 1).toDouble())
                val x0 = srcX.toInt()
                val x1 = (x0 + 1).coerceAtMost(width - 1)
                val fx = srcX - x0
                val oneMinusFx = 1.0 - fx

                val p00 = rgbPixels[y0 * width + x0]
                val p10 = rgbPixels[y0 * width + x1]
                val p01 = rgbPixels[y1 * width + x0]
                val p11 = rgbPixels[y1 * width + x1]

                val w00 = oneMinusFx * oneMinusFy
                val w10 = fx * oneMinusFy
                val w01 = oneMinusFx * fy
                val w11 = fx * fy

                val r = (((p00 ushr 16) and 0xFF) * w00 +
                    ((p10 ushr 16) and 0xFF) * w10 +
                    ((p01 ushr 16) and 0xFF) * w01 +
                    ((p11 ushr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val g = (((p00 ushr 8) and 0xFF) * w00 +
                    ((p10 ushr 8) and 0xFF) * w10 +
                    ((p01 ushr 8) and 0xFF) * w01 +
                    ((p11 ushr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val b = ((p00 and 0xFF) * w00 +
                    (p10 and 0xFF) * w10 +
                    (p01 and 0xFF) * w01 +
                    (p11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)

                out[y * outW + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Triple(out, outW, outH)
    }

    /**
     * Variance of 3x3 4-neighbor Laplacian kernel:
     * [ 0,  1,  0 ]
     * [ 1, -4,  1 ]
     * [ 0,  1,  0 ]
     */
    internal fun computeLaplacianVariance(luma: DoubleArray, width: Int, height: Int): Double {
        if (width < 3 || height < 3) return 0.0
        val innerCount = (width - 2) * (height - 2)
        if (innerCount <= 0) return 0.0

        var sum = 0.0
        var sumSq = 0.0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val lap = luma[idx - width] +
                    luma[idx + width] +
                    luma[idx - 1] +
                    luma[idx + 1] -
                    4.0 * luma[idx]
                sum += lap
                sumSq += lap * lap
            }
        }
        val mean = sum / innerCount.toDouble()
        return (sumSq / innerCount.toDouble() - mean * mean).coerceAtLeast(0.0)
    }
}
