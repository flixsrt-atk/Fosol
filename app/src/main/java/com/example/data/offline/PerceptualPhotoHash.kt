package com.example.data.offline

import android.graphics.Bitmap

/**
 * Pure-Kotlin 64-bit difference hash (dHash) over a 9x8 grayscale grid.
 * Adjacent horizontal pixel gradients yield a 64-bit fingerprint encoded as
 * a 16-character lowercase hex string so duplicate/near-duplicate scans within
 * the last 24 hours can reuse the cached diagnosis without calling cloud AI.
 */
object PerceptualPhotoHash {
    const val DEFAULT_MAX_HAMMING_DISTANCE = 6
    const val DUPLICATE_WINDOW_MS = 24L * 60L * 60L * 1000L

    fun computeDHashHex(bitmap: Bitmap): String {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return computeDHashHexFromRgb(pixels, w, h)
    }

    fun computeDHash64FromRgb(rgbPixels: IntArray, width: Int, height: Int): ULong {
        require(width > 0 && height > 0) { "Image dimensions must be positive." }
        require(rgbPixels.size >= width * height) { "Pixel array smaller than width * height." }

        val gridW = 9
        val gridH = 8
        val luma = DoubleArray(gridW * gridH)

        for (gy in 0 until gridH) {
            val yStart = (gy * height) / gridH
            val yEnd = (((gy + 1) * height) / gridH).coerceAtLeast(yStart + 1).coerceAtMost(height)
            for (gx in 0 until gridW) {
                val xStart = (gx * width) / gridW
                val xEnd = (((gx + 1) * width) / gridW).coerceAtLeast(xStart + 1).coerceAtMost(width)

                var sum = 0.0
                var count = 0
                for (y in yStart until yEnd) {
                    val row = y * width
                    for (x in xStart until xEnd) {
                        val argb = rgbPixels[row + x]
                        val r = (argb ushr 16) and 0xFF
                        val g = (argb ushr 8) and 0xFF
                        val b = argb and 0xFF
                        sum += 0.299 * r + 0.587 * g + 0.114 * b
                        count++
                    }
                }
                luma[gy * gridW + gx] = if (count > 0) sum / count else 0.0
            }
        }

        var hash = 0UL
        for (gy in 0 until gridH) {
            val row = gy * gridW
            for (gx in 0 until 8) {
                val bitIndex = gy * 8 + gx
                if (luma[row + gx] > luma[row + gx + 1]) {
                    hash = hash or (1UL shl bitIndex)
                }
            }
        }
        return hash
    }

    fun computeDHashHexFromRgb(rgbPixels: IntArray, width: Int, height: Int): String =
        computeDHash64FromRgb(rgbPixels, width, height)
            .toString(16)
            .padStart(16, '0')

    fun hammingDistance(hexA: String?, hexB: String?): Int {
        val cleanA = hexA?.trim()?.lowercase()?.takeIf { it.length == 16 } ?: return Int.MAX_VALUE
        val cleanB = hexB?.trim()?.lowercase()?.takeIf { it.length == 16 } ?: return Int.MAX_VALUE
        val a = cleanA.toULongOrNull(16) ?: return Int.MAX_VALUE
        val b = cleanB.toULongOrNull(16) ?: return Int.MAX_VALUE
        return (a xor b).countOneBits()
    }

    fun isDuplicate(
        hexA: String?,
        hexB: String?,
        maxDistance: Int = DEFAULT_MAX_HAMMING_DISTANCE
    ): Boolean = hammingDistance(hexA, hexB) <= maxDistance
}
