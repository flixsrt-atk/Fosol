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
import java.io.File
import java.security.MessageDigest

object ScanImageCodec {
    private const val MAX_DIM_PX = 420
    private const val MAX_BASE64_CHARS = 140_000
    const val THUMB_MAX_DIM_PX = 200
    const val THUMB_MAX_RAW_BYTES = 14_800
    const val THUMB_MAX_BASE64_CHARS = 24_000
    const val DISK_CACHE_MAX_BYTES = 50L * 1024L * 1024L
    private const val DISK_CACHE_DIR = "scan_media_cache"
    private const val CACHE_MAX_ENTRIES = 24
    private const val SCAN_ID_CACHE_MAX_ENTRIES = 16

    private val decodedCache = object : LruCache<String, Bitmap>(CACHE_MAX_ENTRIES) {}
    private val scanBitmapById = object : LruCache<String, Bitmap>(SCAN_ID_CACHE_MAX_ENTRIES) {}
    private val diskCacheLock = Any()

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

    fun encodeThumbnailBase64(bitmap: Bitmap): String? {
        return try {
            val baos = ByteArrayOutputStream()
            val dims = listOf(THUMB_MAX_DIM_PX, 160, 128)
            for (dim in dims) {
                val scaled = scaleDown(bitmap, dim)
                var quality = 62
                while (quality >= 26) {
                    baos.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    if (bytes.size <= THUMB_MAX_RAW_BYTES) {
                        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        if (encoded.length <= THUMB_MAX_BASE64_CHARS) {
                            return encoded
                        }
                    }
                    quality -= 12
                }
            }
            val bytes = baos.toByteArray()
            if (bytes.isNotEmpty() && bytes.size <= THUMB_MAX_RAW_BYTES) {
                Base64.encodeToString(bytes, Base64.NO_WRAP).takeIf { it.length <= THUMB_MAX_BASE64_CHARS }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun encodeThumbnailFromBase64(fullBase64: String?): String? {
        if (fullBase64.isNullOrBlank()) return null
        return withContext(Dispatchers.Default) {
            try {
                val decoded = decodeFromBase64(fullBase64) ?: return@withContext null
                encodeThumbnailBase64(decoded)
            } catch (_: Throwable) {
                null
            }
        }
    }

    suspend fun encodeCompactThumbBase64(existingBase64: String?): String? {
        if (existingBase64.isNullOrBlank()) return null
        if (existingBase64.length <= THUMB_MAX_BASE64_CHARS) return existingBase64
        return encodeThumbnailFromBase64(existingBase64)
    }

    fun getCachedBitmap(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        val key = cacheKey(encoded)
        return decodedCache.get(key)?.takeIf { !it.isRecycled }
    }

    fun getCachedBitmapForScan(scanId: String): Bitmap? {
        if (scanId.isBlank()) return null
        return scanBitmapById.get(scanId)?.takeIf { !it.isRecycled }
    }

    fun putCachedBitmapForScan(scanId: String, bitmap: Bitmap) {
        if (scanId.isBlank() || bitmap.isRecycled) return
        scanBitmapById.put(scanId, bitmap)
    }

    fun evictMemoryForScan(scanId: String) {
        if (scanId.isNotBlank()) {
            scanBitmapById.remove(scanId)
        }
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

    suspend fun putDiskCachedImageBase64(
        context: Context,
        scanId: String,
        imageBase64: String,
        maxBytes: Long = DISK_CACHE_MAX_BYTES
    ) = withContext(Dispatchers.IO) {
        if (scanId.isBlank() || imageBase64.isBlank()) return@withContext
        synchronized(diskCacheLock) {
            val dir = diskCacheDir(context)
            val file = File(dir, diskFileName(scanId))
            runCatching {
                file.writeText(imageBase64, Charsets.UTF_8)
                file.setLastModified(System.currentTimeMillis())
                enforceDiskLruLocked(dir, maxBytes)
            }
        }
    }

    suspend fun getDiskCachedImageBase64(context: Context, scanId: String): String? =
        withContext(Dispatchers.IO) {
            if (scanId.isBlank()) return@withContext null
            synchronized(diskCacheLock) {
                val dir = diskCacheDir(context)
                val file = File(dir, diskFileName(scanId))
                if (!file.exists() || !file.isFile) return@withContext null
                runCatching {
                    val content = file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
                    if (content != null) {
                        file.setLastModified(System.currentTimeMillis())
                    }
                    content
                }.getOrNull()
            }
        }

    suspend fun getDiskCachedBitmap(context: Context, scanId: String): Bitmap? {
        getCachedBitmapForScan(scanId)?.let { return it }
        val encoded = getDiskCachedImageBase64(context, scanId) ?: return null
        val decoded = decodeFromBase64Async(encoded) ?: return null
        putCachedBitmapForScan(scanId, decoded)
        return decoded
    }

    suspend fun evictDiskCachedImage(context: Context, scanId: String) =
        withContext(Dispatchers.IO) {
            if (scanId.isBlank()) return@withContext
            evictMemoryForScan(scanId)
            synchronized(diskCacheLock) {
                val file = File(diskCacheDir(context), diskFileName(scanId))
                if (file.exists()) {
                    file.delete()
                }
            }
        }

    suspend fun clearAllCaches(context: Context) = withContext(Dispatchers.IO) {
        decodedCache.evictAll()
        scanBitmapById.evictAll()
        synchronized(diskCacheLock) {
            val dir = diskCacheDir(context)
            dir.listFiles()?.forEach { file ->
                file.delete()
            }
        }
    }

    fun diskCacheSizeBytes(context: Context): Long {
        synchronized(diskCacheLock) {
            val dir = diskCacheDir(context)
            return dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        }
    }

    private fun diskCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, DISK_CACHE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun enforceDiskLruLocked(dir: File, maxBytes: Long) {
        val files = dir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files) {
            if (total <= maxBytes) break
            val len = file.length()
            if (file.delete()) {
                total -= len
            }
        }
    }

    private fun diskFileName(scanId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(scanId.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) } + ".b64"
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
