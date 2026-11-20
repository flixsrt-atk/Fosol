package com.example.data.offline

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

object ScanImageCodec {
    private const val MAX_DIM_PX = 420
    private const val MAX_BASE64_CHARS = 140_000

    fun encodeToBase64(bitmap: Bitmap): String? {
        return try {
            val scaled = scaleDown(bitmap, MAX_DIM_PX)
            val baos = ByteArrayOutputStream()
            var quality = 68
            var encoded = ""
            while (quality >= 38) {
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val bytes = baos.toByteArray()
                encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length <= MAX_BASE64_CHARS) {
                    return encoded
                }
                quality -= 10
            }
            if (encoded.length <= MAX_BASE64_CHARS) encoded else null
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeFromBase64(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w.coerceAtLeast(1), maxDim.toFloat() / h.coerceAtLeast(1))
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
