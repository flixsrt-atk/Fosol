package com.example.data.location

import android.content.Context
import android.util.Log
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import org.json.JSONArray
import kotlin.math.roundToInt

data class UpazilaAgriOfficeEntry(
    val name: String,
    val upazila: String,
    val district: String,
    val lat: Double,
    val lon: Double,
    val phone: String?,
    val source: String
) {
    fun toNearbyPlace(distanceMeters: Int): NearbyPlace {
        val cleanId = "upazila_${upazila}_${district}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return NearbyPlace(
            id = cleanId,
            name = name,
            type = PlaceType.KRISHI_OFFICE,
            latitude = lat,
            longitude = lon,
            distanceMeters = distanceMeters.coerceAtLeast(10),
            address = listOf(upazila, district).filter { it.isNotBlank() }.joinToString(", "),
            phone = phone,
            isFallbackReference = true,
            sourceLabel = source
        )
    }
}

object UpazilaAgriOfficeCatalog {
    private const val TAG = "UpazilaAgriOfficeCatalog"
    private const val ASSET_NAME = "upazila_agri_offices.json"

    @Volatile
    private var cachedEntries: List<UpazilaAgriOfficeEntry>? = null

    fun loadEntries(context: Context?): List<UpazilaAgriOfficeEntry> {
        cachedEntries?.let { return it }
        if (context == null) return emptyList()
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(ASSET_NAME)
                .bufferedReader()
                .use { it.readText() }
            parseJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed loading $ASSET_NAME", err)
        }.getOrNull().orEmpty()
        if (parsed.isNotEmpty()) {
            cachedEntries = parsed
        }
        return parsed
    }

    internal fun parseJson(jsonText: String): List<UpazilaAgriOfficeEntry> {
        if (jsonText.isBlank()) return emptyList()
        val arr = JSONArray(jsonText)
        val out = mutableListOf<UpazilaAgriOfficeEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val upazila = obj.optString("upazila").trim()
            val district = obj.optString("district").trim()
            val lat = obj.optDouble("lat", Double.NaN)
            val lon = obj.optDouble("lon", Double.NaN)
            if (name.isEmpty() || lat.isNaN() || lon.isNaN()) continue
            val rawPhone = if (obj.isNull("phone")) "" else obj.optString("phone", "")
            val cleanPhone = rawPhone.trim().takeIf {
                it.isNotEmpty() && !it.contains("TODO", ignoreCase = true)
            }
            val source = obj.optString("source").trim()
                .ifBlank { "Placeholder Upazila Directory (verify at dae.gov.bd)" }
            out.add(
                UpazilaAgriOfficeEntry(
                    name = name,
                    upazila = upazila,
                    district = district,
                    lat = lat,
                    lon = lon,
                    phone = cleanPhone,
                    source = source
                )
            )
        }
        return out
    }

    fun findNearest(
        context: Context?,
        originLat: Double?,
        originLon: Double?,
        limit: Int = 3,
        maxDistanceKm: Double = 80.0
    ): List<NearbyPlace> {
        val entries = loadEntries(context)
        if (entries.isEmpty()) return emptyList()
        val anchorLat = originLat ?: 23.7592
        val anchorLon = originLon ?: 90.3845
        return entries
            .map { entry ->
                val distKm = NearbyLocatorService.haversineKm(anchorLat, anchorLon, entry.lat, entry.lon)
                entry to distKm
            }
            .filter { it.second <= maxDistanceKm }
            .sortedBy { it.second }
            .take(limit.coerceIn(1, 6))
            .map { (entry, distKm) ->
                entry.toNearbyPlace(distanceMeters = (distKm * 1000.0).roundToInt())
            }
    }
}
