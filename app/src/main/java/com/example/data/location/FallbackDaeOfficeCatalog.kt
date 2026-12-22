package com.example.data.location

import android.content.Context
import android.util.Log
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.model.RecommendedProduct
import com.example.i18n.AppLanguage
import org.json.JSONArray
import kotlin.math.roundToInt

data class FallbackDaeOfficeEntry(
    val id: String,
    val divisionBn: String,
    val divisionEn: String,
    val nameBn: String,
    val nameEn: String,
    val addressBn: String,
    val addressEn: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String? = null,
    val verified: Boolean = false
) {
    fun isVerifiedDisplaySafe(): Boolean {
        if (!verified) return false
        val cleanPhone = phone?.trim().orEmpty()
        if (id.isBlank() || cleanPhone.isBlank()) return false
        return listOf(
            id,
            divisionBn,
            divisionEn,
            nameBn,
            nameEn,
            addressBn,
            addressEn,
            cleanPhone
        ).none { RecommendedProduct.containsPlaceholderMarker(it) }
    }

    fun toNearbyPlace(
        distanceMeters: Int,
        language: AppLanguage
    ): NearbyPlace = NearbyPlace(
        id = id,
        name = if (language == AppLanguage.BANGLA) nameBn else nameEn,
        type = PlaceType.KRISHI_OFFICE,
        latitude = latitude,
        longitude = longitude,
        distanceMeters = distanceMeters.coerceAtLeast(10),
        address = if (language == AppLanguage.BANGLA) addressBn else addressEn,
        phone = phone?.trim()?.takeIf { it.isNotBlank() && !RecommendedProduct.containsPlaceholderMarker(it) },
        isFallbackReference = true
    )
}

object FallbackDaeOfficeCatalog {
    private const val TAG = "FallbackDaeOffices"
    private const val ASSET_NAME = "fallback_dae_offices.json"
    private const val DEFAULT_BD_LAT = 23.8103
    private const val DEFAULT_BD_LON = 90.4125

    @Volatile
    private var cachedEntries: List<FallbackDaeOfficeEntry>? = null

    fun loadEntries(context: Context?): List<FallbackDaeOfficeEntry> {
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

        cachedEntries = parsed
        return parsed
    }

    internal fun parseJson(jsonText: String): List<FallbackDaeOfficeEntry> {
        if (jsonText.isBlank()) return emptyList()
        val arr = JSONArray(jsonText)
        val list = mutableListOf<FallbackDaeOfficeEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            val verified = obj.optBoolean("verified", false)
            if (id.isEmpty() || lat.isNaN() || lon.isNaN()) continue
            val verificationNote = obj.optString("verificationNote", "").trim()
            if (RecommendedProduct.containsPlaceholderMarker(verificationNote)) continue
            val rawPhone = if (obj.isNull("phone")) "" else obj.optString("phone", "")
            val safePhone = rawPhone.trim().takeIf {
                it.isNotEmpty() && !RecommendedProduct.containsPlaceholderMarker(it)
            }
            val entry = FallbackDaeOfficeEntry(
                id = id,
                divisionBn = obj.optString("divisionBn", "").trim(),
                divisionEn = obj.optString("divisionEn", "").trim(),
                nameBn = obj.optString("nameBn", "").trim(),
                nameEn = obj.optString("nameEn", "").trim(),
                addressBn = obj.optString("addressBn", "").trim(),
                addressEn = obj.optString("addressEn", "").trim(),
                latitude = lat,
                longitude = lon,
                phone = safePhone,
                verified = verified
            )
            if (entry.isVerifiedDisplaySafe() && entry.nameBn.isNotBlank() && entry.nameEn.isNotBlank()) {
                list.add(entry)
            }
        }
        return list
    }

    fun findNearest(
        context: Context?,
        originLat: Double?,
        originLon: Double?,
        language: AppLanguage,
        limit: Int = 5,
        maxDistanceKm: Double = 250.0
    ): List<NearbyPlace> {
        val entries = loadEntries(context)
        if (entries.isEmpty()) return emptyList()
        val refLat = originLat ?: DEFAULT_BD_LAT
        val refLon = originLon ?: DEFAULT_BD_LON
        val sorted = entries.map { entry ->
            val km = NearbyLocatorService.haversineKm(refLat, refLon, entry.latitude, entry.longitude)
            val distM = (km * 1000.0).roundToInt().coerceAtLeast(100)
            km to entry.toNearbyPlace(distM, language)
        }.sortedBy { it.first }

        val withinRange = sorted.filter { it.first <= maxDistanceKm }.map { it.second }
        return if (withinRange.isNotEmpty()) {
            withinRange.take(limit)
        } else {
            sorted.take(limit.coerceAtMost(3)).map { it.second }
        }
    }
}
