package com.example.data.location

import android.content.Context
import android.util.Log
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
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
    val phone: String? = null
) {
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
        phone = phone?.takeIf { it.isNotBlank() && !it.startsWith("TODO", ignoreCase = true) },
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
        if (context == null) return builtInPlaceholderEntries()
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(ASSET_NAME)
                .bufferedReader()
                .use { it.readText() }
            parseJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed loading $ASSET_NAME; using built-in placeholder hubs", err)
        }.getOrNull().orEmpty()

        val resolved = if (parsed.isNotEmpty()) parsed else builtInPlaceholderEntries()
        cachedEntries = resolved
        return resolved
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
            if (id.isEmpty() || lat.isNaN() || lon.isNaN()) continue
            val rawPhone = if (obj.isNull("phone")) "" else obj.optString("phone", "")
            val safePhone = rawPhone.trim().takeIf {
                it.isNotEmpty() && !it.startsWith("TODO", ignoreCase = true)
            }
            list.add(
                FallbackDaeOfficeEntry(
                    id = id,
                    divisionBn = obj.optString("divisionBn", "").trim(),
                    divisionEn = obj.optString("divisionEn", "").trim(),
                    nameBn = obj.optString("nameBn", "").trim().ifBlank { "কৃষি অফিস রেফারেন্স" },
                    nameEn = obj.optString("nameEn", "").trim().ifBlank { "Agriculture Office Reference" },
                    addressBn = obj.optString("addressBn", "").trim(),
                    addressEn = obj.optString("addressEn", "").trim(),
                    latitude = lat,
                    longitude = lon,
                    phone = safePhone
                )
            )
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

    private fun builtInPlaceholderEntries(): List<FallbackDaeOfficeEntry> = listOf(
        FallbackDaeOfficeEntry(
            id = "dae_ref_dhaka",
            divisionBn = "ঢাকা বিভাগ",
            divisionEn = "Dhaka Division",
            nameBn = "ঢাকা আঞ্চলিক কৃষি তথ্য কেন্দ্র (DAE রেফারেন্স)",
            nameEn = "Dhaka Regional DAE Reference",
            addressBn = "TODO: খামারবাড়ি / সঠিক ঢাকা DAE ঠিকানা যাচাই করুন",
            addressEn = "TODO: Verify exact Khamarbari / Dhaka DAE office address",
            latitude = 23.7592,
            longitude = 90.3845,
            phone = null
        ),
        FallbackDaeOfficeEntry(
            id = "dae_ref_bogura",
            divisionBn = "রাজশাহী বিভাগ",
            divisionEn = "Rajshahi Division",
            nameBn = "বগুড়া আঞ্চলিক কৃষি অফিস (DAE রেফারেন্স)",
            nameEn = "Bogura Regional Agriculture Office Reference (DAE)",
            addressBn = "TODO: বগুড়া সদর DAE অফিসের ঠিকানা যাচাই করুন",
            addressEn = "TODO: Verify exact Bogura DAE office address",
            latitude = 24.8465,
            longitude = 89.3776,
            phone = null
        ),
        FallbackDaeOfficeEntry(
            id = "dae_ref_khulna",
            divisionBn = "খুলনা বিভাগ",
            divisionEn = "Khulna Division",
            nameBn = "খুলনা আঞ্চলিক কৃষি অফিস (DAE রেফারেন্স)",
            nameEn = "Khulna Regional Agriculture Office Reference (DAE)",
            addressBn = "TODO: খুলনা সদর DAE অফিসের ঠিকানা যাচাই করুন",
            addressEn = "TODO: Verify exact Khulna DAE office address",
            latitude = 22.8456,
            longitude = 89.5403,
            phone = null
        )
    )
}
