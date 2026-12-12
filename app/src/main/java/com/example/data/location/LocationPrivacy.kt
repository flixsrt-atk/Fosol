package com.example.data.location

import kotlin.math.roundToLong

/**
 * Privacy helper ensuring raw GPS coordinates are never uploaded to Cloud Firestore.
 * Grid step of 0.045 degrees corresponds to roughly 5 km at Bangladesh latitudes (~23.7 N).
 */
object LocationPrivacy {
    const val GRID_STEP_DEGREES: Double = 0.045

    fun coarsenCoordinateTo5Km(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return value
        val buckets = (value / GRID_STEP_DEGREES).roundToLong()
        val rounded = buckets * GRID_STEP_DEGREES
        // Round to 4 decimal places for clean serialization stability
        return (rounded * 10_000.0).roundToLong() / 10_000.0
    }

    fun coarsenLatLon(latitude: Double?, longitude: Double?): Pair<Double?, Double?> {
        val safeLat = latitude
            ?.takeIf { !it.isNaN() && !it.isInfinite() && it in -90.0..90.0 }
            ?.let { coarsenCoordinateTo5Km(it).coerceIn(-90.0, 90.0) }
        val safeLon = longitude
            ?.takeIf { !it.isNaN() && !it.isInfinite() && it in -180.0..180.0 }
            ?.let { coarsenCoordinateTo5Km(it).coerceIn(-180.0, 180.0) }
        return safeLat to safeLon
    }

    fun coarsenTo2Decimals(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return value
        return (value * 100.0).roundToLong() / 100.0
    }

    fun coarsenLatLon2Decimals(latitude: Double?, longitude: Double?): Pair<Double?, Double?> {
        val safeLat = latitude
            ?.takeIf { !it.isNaN() && !it.isInfinite() && it in -90.0..90.0 }
            ?.let { coarsenTo2Decimals(it).coerceIn(-90.0, 90.0) }
        val safeLon = longitude
            ?.takeIf { !it.isNaN() && !it.isInfinite() && it in -180.0..180.0 }
            ?.let { coarsenTo2Decimals(it).coerceIn(-180.0, 180.0) }
        return safeLat to safeLon
    }

    fun bucket2Decimals(value: Double?): String {
        val safe = value?.takeIf { !it.isNaN() && !it.isInfinite() } ?: return "none"
        return String.format(java.util.Locale.US, "%.2f", coarsenTo2Decimals(safe))
    }

    /**
     * Produces a privacy-safe location string for AI prompts containing at most district/upazila
     * name and/or 2-decimal rounded coordinates (~1.1 km), never exact GPS precision.
     */
    fun formatCoarseLocationForAi(
        locationLabel: String?,
        latitude: Double? = null,
        longitude: Double? = null
    ): String {
        val cleanLabel = locationLabel?.trim()?.takeIf { it.isNotBlank() }?.take(100)
        val (lat2, lon2) = coarsenLatLon2Decimals(latitude, longitude)
        val coordText = if (lat2 != null && lon2 != null) {
            String.format(java.util.Locale.US, "%.2f, %.2f", lat2, lon2)
        } else {
            null
        }
        return when {
            cleanLabel != null && coordText != null -> "$cleanLabel (approx. $coordText)"
            cleanLabel != null -> cleanLabel
            coordText != null -> "approx. $coordText"
            else -> ""
        }
    }
}
