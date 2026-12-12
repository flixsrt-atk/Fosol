package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ScanImageCodec {
    private const val MAX_DIM_PX = 420
    private const val MAX_BASE64_CHARS = 140_000
    private const val CACHE_MAX_ENTRIES = 24

    private val decodedCache = object : LruCache<String, Bitmap>(CACHE_MAX_ENTRIES) {}

    suspend fun decodeDownsampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 1200
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { opts ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            } ?: return@withContext null

            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxSide <= 0) return@withContext null
            var sampleSize = 1
            while (maxSide / sampleSize > maxDimPx) {
                sampleSize *= 2
            }
            context.contentResolver.openInputStream(uri)?.use { decodeStream ->
                BitmapFactory.decodeStream(
                    decodeStream,
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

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

    suspend fun encodeCompactThumbBase64(existingBase64: String?): String? {
        if (existingBase64.isNullOrBlank()) return null
        if (existingBase64.length <= 55_000) return existingBase64
        return withContext(Dispatchers.Default) {
            try {
                val decoded = decodeFromBase64(existingBase64) ?: return@withContext null
                val scaled = scaleDown(decoded, 160)
                val baos = ByteArrayOutputStream()
                var quality = 56
                var encoded = ""
                while (quality >= 30) {
                    baos.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (encoded.length <= 55_000) return@withContext encoded
                    quality -= 10
                }
                if (encoded.length <= 55_000) encoded else null
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun getCachedBitmap(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        val key = cacheKey(encoded)
        return decodedCache.get(key)?.takeIf { !it.isRecycled }
    }

    suspend fun decodeFromBase64Async(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        getCachedBitmap(encoded)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeFromBase64(encoded)
        }
    }

    fun decodeFromBase64(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        val key = cacheKey(encoded)
        decodedCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        return try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also { bmp ->
                decodedCache.put(key, bmp)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun cacheKey(encoded: String): String {
        val len = encoded.length
        val prefix = encoded.take(16)
        val suffix = encoded.takeLast(16)
        return "$len:${encoded.hashCode()}:$prefix:$suffix"
    }

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w.coerceAtLeast(1), maxDim.toFloat() / h.coerceAtLeast(1))
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return source.scale(targetW, targetH)
    }
}
