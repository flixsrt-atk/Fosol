package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.graphics.scale
import com.example.data.model.CropType
import com.example.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PendingScanItem(
    val id: String,
    val userId: String,
    val imagePath: String,
    val cropType: CropType,
    val cropVariety: String? = null,
    val farmerNotes: String? = null,
    val farmId: String?,
    val farmName: String?,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val languageCode: String,
    val parentScanId: String? = null,
    val createdAtMillis: Long,
    val lastError: String? = null
)

class PendingScanQueue(context: Context) {

    private val appContext = context.applicationContext
    private val queueDir by lazy { File(appContext.filesDir, "pending_scans") }
    private val manifestFile by lazy { File(queueDir, "queue.json") }
    private val mutex = Mutex()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val itemsFlow = MutableStateFlow<List<PendingScanItem>>(emptyList())
    private var manifestLoaded = false

    init {
        ioScope.launch {
            mutex.withLock {
                ensureLoadedLocked()
            }
        }
    }

    private fun ensureLoadedLocked() {
        if (manifestLoaded) return
        queueDir.mkdirs()
        itemsFlow.value = readManifestSync()
        manifestLoaded = true
    }

    fun observePending(userId: String): Flow<List<PendingScanItem>> =
        itemsFlow.map { list ->
            list.filter { it.userId == userId }
                .sortedBy { it.createdAtMillis }
        }

    suspend fun getPendingForUser(userId: String): List<PendingScanItem> = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            itemsFlow.value
                .filter { it.userId == userId }
                .sortedBy { it.createdAtMillis }
        }
    }

    suspend fun enqueue(
        userId: String,
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        farmId: String?,
        farmName: String?,
        locationLabel: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        language: AppLanguage,
        parentScanId: String? = null
    ): PendingScanItem = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        queueDir.mkdirs()
        val imageFile = File(queueDir, "$id.jpg")
        val scaled = scaleBitmap(bitmap, maxDim = 1024)
        FileOutputStream(imageFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        val item = PendingScanItem(
            id = id,
            userId = userId,
            imagePath = imageFile.absolutePath,
            cropType = cropType,
            cropVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }?.take(100),
            farmerNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }?.take(240),
            farmId = farmId?.takeIf { it.isNotBlank() },
            farmName = farmName?.takeIf { it.isNotBlank() },
            locationLabel = locationLabel?.trim()?.takeIf { it.isNotBlank() }?.take(140),
            latitude = latitude?.takeIf { !it.isNaN() && !it.isInfinite() },
            longitude = longitude?.takeIf { !it.isNaN() && !it.isInfinite() },
            languageCode = language.code,
            parentScanId = parentScanId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            createdAtMillis = System.currentTimeMillis(),
            lastError = null
        )
        mutex.withLock {
            ensureLoadedLocked()
            val updated = itemsFlow.value + item
            writeManifestSync(updated)
            itemsFlow.value = updated
        }
        item
    }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = itemsFlow.value
            val target = current.firstOrNull { it.id == id }
            if (target != null) {
                runCatching { File(target.imagePath).delete() }
            }
            val updated = current.filterNot { it.id == id }
            writeManifestSync(updated)
            itemsFlow.value = updated
        }
    }

    suspend fun clearForUser(userId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = itemsFlow.value
            current.filter { it.userId == userId }.forEach { item ->
                runCatching { File(item.imagePath).delete() }
            }
            val remaining = current.filterNot { it.userId == userId }
            writeManifestSync(remaining)
            itemsFlow.value = remaining
        }
    }

    suspend fun updateError(id: String, error: String?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val updated = itemsFlow.value.map { item ->
                if (item.id == id) item.copy(lastError = error) else item
            }
            writeManifestSync(updated)
            itemsFlow.value = updated
        }
    }

    suspend fun loadBitmap(imagePath: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(imagePath)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    private fun readManifestSync(): List<PendingScanItem> {
        return try {
            if (!manifestFile.exists()) return emptyList()
            val text = manifestFile.readText()
            if (text.isBlank()) return emptyList()
            val array = JSONArray(text)
            val result = mutableListOf<PendingScanItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val userId = obj.optString("userId")
                val imagePath = obj.optString("imagePath")
                if (id.isBlank() || userId.isBlank() || imagePath.isBlank()) continue
                if (!File(imagePath).exists()) continue
                val lat = if (obj.has("latitude")) obj.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() } else null
                val lon = if (obj.has("longitude")) obj.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() } else null
                result.add(
                    PendingScanItem(
                        id = id,
                        userId = userId,
                        imagePath = imagePath,
                        cropType = CropType.fromWire(obj.optString("cropType")),
                        cropVariety = obj.optString("cropVariety").takeIf { it.isNotBlank() },
                        farmerNotes = obj.optString("farmerNotes").takeIf { it.isNotBlank() },
                        farmId = obj.optString("farmId").takeIf { it.isNotBlank() },
                        farmName = obj.optString("farmName").takeIf { it.isNotBlank() },
                        locationLabel = obj.optString("locationLabel").takeIf { it.isNotBlank() },
                        latitude = lat,
                        longitude = lon,
                        languageCode = obj.optString("languageCode", AppLanguage.BANGLA.code),
                        parentScanId = obj.optString("parentScanId").takeIf { it.isNotBlank() },
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        lastError = obj.optString("lastError").takeIf { it.isNotBlank() }
                    )
                )
            }
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading pending scans manifest", e)
            emptyList()
        }
    }

    private fun writeManifestSync(items: List<PendingScanItem>) {
        try {
            val array = JSONArray()
            items.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("userId", item.userId)
                    put("imagePath", item.imagePath)
                    put("cropType", item.cropType.wireName)
                    put("cropVariety", item.cropVariety.orEmpty())
                    put("farmerNotes", item.farmerNotes.orEmpty())
                    put("farmId", item.farmId.orEmpty())
                    put("farmName", item.farmName.orEmpty())
                    put("locationLabel", item.locationLabel.orEmpty())
                    if (item.latitude != null) put("latitude", item.latitude)
                    if (item.longitude != null) put("longitude", item.longitude)
                    put("languageCode", item.languageCode)
                    put("parentScanId", item.parentScanId.orEmpty())
                    put("createdAtMillis", item.createdAtMillis)
                    put("lastError", item.lastError.orEmpty())
                }
                array.put(obj)
            }
            manifestFile.writeText(array.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing pending scans manifest", e)
        }
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return source.scale(targetW, targetH)
    }

    private companion object {
        const val TAG = "PendingScanQueue"
    }
}
