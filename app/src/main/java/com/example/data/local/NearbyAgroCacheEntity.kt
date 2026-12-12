package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.location.LocationPrivacy
import com.example.data.location.NearbyLocatorService
import com.example.data.model.NearbyPlace
import com.example.data.offline.DiseaseKnowledgeCatalog

@Entity(
    tableName = "nearby_agro_cache",
    indices = [Index(value = ["userId", "cachedAtEpochMs"])]
)
data class NearbyAgroCacheEntity(
    val userId: String,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val placesJson: String = "[]",
    val cachedAtEpochMs: Long,
    val richPlacesJson: String = "[]",
    val isApproximateLocation: Boolean = false,
    val latBucket: String = LocationPrivacy.bucket2Decimals(latitude),
    val lonBucket: String = LocationPrivacy.bucket2Decimals(longitude),
    val radiusMeters: Int = 5_000,
    val categoriesKey: String = "ALL",
    @PrimaryKey val cacheKey: String = buildCacheKey(userId, latitude, longitude, radiusMeters, categoriesKey)
) {
    fun placesList(): List<String> = DiseaseKnowledgeCatalog.decodeStringArray(placesJson)

    fun richPlacesList(): List<NearbyPlace> = NearbyLocatorService.decodeRichPlacesJson(richPlacesJson)

    companion object {
        fun buildCacheKey(
            userId: String,
            lat: Double?,
            lon: Double?,
            radiusMeters: Int,
            categoriesKey: String
        ): String {
            val safeUid = userId.ifBlank { "anon" }
            val latB = LocationPrivacy.bucket2Decimals(lat)
            val lonB = LocationPrivacy.bucket2Decimals(lon)
            val cats = categoriesKey.ifBlank { "ALL" }
            return "$safeUid|$latB|$lonB|$radiusMeters|$cats"
        }
    }
}
