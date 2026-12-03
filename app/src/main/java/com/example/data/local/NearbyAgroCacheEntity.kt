package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.location.NearbyLocatorService
import com.example.data.model.NearbyPlace
import com.example.data.offline.DiseaseKnowledgeCatalog

@Entity(tableName = "nearby_agro_cache")
data class NearbyAgroCacheEntity(
    @PrimaryKey val userId: String,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val placesJson: String = "[]",
    val cachedAtEpochMs: Long,
    val richPlacesJson: String = "[]",
    val isApproximateLocation: Boolean = false
) {
    fun placesList(): List<String> = DiseaseKnowledgeCatalog.decodeStringArray(placesJson)

    fun richPlacesList(): List<NearbyPlace> = NearbyLocatorService.decodeRichPlacesJson(richPlacesJson)
}
