package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.NearbyAgroCacheDao
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.i18n.AppLanguage
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationSnapshot(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null
)

data class NearbyPlaceEntry(
    val displayText: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class NearbyContextReport(
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val nearbyAgroPlaces: List<String> = emptyList(),
    val lookupAttemptedOnline: Boolean = false
)

class NearbyLocatorService(
    context: Context,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val nearbyAgroCacheDao: NearbyAgroCacheDao? = null
) {
    private val appContext = context.applicationContext
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(appContext) }

    fun observeCachedNearby(userId: String): Flow<NearbyAgroCacheEntity?> =
        nearbyAgroCacheDao?.observeLatest(userId) ?: flowOf(null)

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    /**
     * Captures GPS/network coordinates cleanly without blocking scan flow (4s max).
     * Works both online and offline (falls back to farmLocationHint if permission denied or GPS unavailable).
     */
    suspend fun captureLocationSnapshot(
        farmLocationHint: String?,
        language: AppLanguage
    ): LocationSnapshot {
        val cleanHint = farmLocationHint?.trim()?.takeIf { it.isNotBlank() }?.take(140)
        if (!hasLocationPermission()) {
            return LocationSnapshot(locationLabel = cleanHint)
        }
        val location = getCurrentOrLastLocation() ?: return LocationSnapshot(locationLabel = cleanHint)
        val resolvedLabel = reverseGeocode(location.latitude, location.longitude, language)
            ?: cleanHint
        return LocationSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            locationLabel = resolvedLabel
        )
    }

    /**
     * Resolves real nearby agro/pesticide/market spots and agriculture offices
     * around the farmer's coordinates (or forward-geocoded farmLocationHint) using OpenStreetMap Overpass API.
     */
    suspend fun resolveNearbyContext(
        snapshot: LocationSnapshot?,
        farmLocationHint: String?,
        language: AppLanguage,
        userId: String? = null
    ): NearbyContextReport = withContext(Dispatchers.IO) {
        val cleanHint = farmLocationHint?.trim()?.takeIf { it.isNotBlank() }?.take(140)
        var lat = snapshot?.latitude
        var lon = snapshot?.longitude
        var label = snapshot?.locationLabel?.trim()?.takeIf { it.isNotBlank() } ?: cleanHint

        if (lat == null || lon == null) {
            if (hasLocationPermission()) {
                val loc = getCurrentOrLastLocation()
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                }
            }
        }

        if ((lat == null || lon == null) && !label.isNullOrBlank()) {
            val geocoded = forwardGeocode(label, language)
            if (geocoded != null) {
                lat = geocoded.first
                lon = geocoded.second
            }
        }

        if (lat == null || lon == null) {
            return@withContext NearbyContextReport(
                locationLabel = label,
                lookupAttemptedOnline = false
            )
        }

        if (label.isNullOrBlank()) {
            label = reverseGeocode(lat, lon, language) ?: cleanHint
        }

        val agroPlaces = queryOverpassNearby(lat, lon, language).take(MAX_PLACES_PER_CATEGORY)
        val report = NearbyContextReport(
            locationLabel = label?.take(140),
            latitude = lat,
            longitude = lon,
            nearbyAgroPlaces = agroPlaces,
            lookupAttemptedOnline = true
        )
        if (!userId.isNullOrBlank() && agroPlaces.isNotEmpty()) {
            runCatching {
                nearbyAgroCacheDao?.upsert(
                    NearbyAgroCacheEntity(
                        userId = userId,
                        locationLabel = report.locationLabel,
                        latitude = report.latitude,
                        longitude = report.longitude,
                        placesJson = DiseaseKnowledgeCatalog.encodeStringArray(agroPlaces),
                        cachedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
        report
    }

    @SuppressLint("MissingPermission")
    private suspend fun getCurrentOrLastLocation(): Location? {
        if (!hasLocationPermission()) return null
        return try {
            val cts = CancellationTokenSource()
            val fresh = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .await()
            }
            if (fresh != null) return fresh
            cts.cancel()

            val last = withTimeoutOrNull(1500L) {
                fusedClient.lastLocation.await()
            }
            if (last != null) return last

            val highAccCts = CancellationTokenSource()
            val highAcc = withTimeoutOrNull(3_000L) {
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, highAccCts.token)
                    .await()
            }
            if (highAcc == null) highAccCts.cancel()
            highAcc
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            Log.w(TAG, "Location permission revoked", se)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read fused location", e)
            null
        }
    }

    private suspend fun reverseGeocode(
        lat: Double,
        lon: Double,
        language: AppLanguage
    ): String? = withContext(Dispatchers.IO) {
        if (Geocoder.isPresent()) {
            try {
                val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
                val geocoder = Geocoder(appContext, locale)
                val addresses = getAddressesFromLocation(geocoder, lat, lon)
                val formatted = formatAddressLabel(addresses.firstOrNull())
                if (!formatted.isNullOrBlank()) return@withContext formatted
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.d(TAG, "Android Geocoder unavailable: ${e.message}")
            }
        }
        reverseGeocodeNominatim(lat, lon, language)
    }

    private fun reverseGeocodeNominatim(
        lat: Double,
        lon: Double,
        language: AppLanguage
    ): String? {
        return try {
            val langTag = if (language == AppLanguage.BANGLA) "bn,en" else "en,bn"
            val url = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=14&accept-language=%s",
                lat,
                lon,
                langTag
            )
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "HealthyCropping-Android/1.0")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                val root = JSONObject(body)
                val addr = root.optJSONObject("address")
                val primary = listOfNotNull(
                    addr?.optString("suburb")?.takeIf { it.isNotBlank() },
                    addr?.optString("village")?.takeIf { it.isNotBlank() },
                    addr?.optString("town")?.takeIf { it.isNotBlank() },
                    addr?.optString("city_district")?.takeIf { it.isNotBlank() },
                    addr?.optString("city")?.takeIf { it.isNotBlank() },
                    addr?.optString("county")?.takeIf { it.isNotBlank() },
                    addr?.optString("state_district")?.takeIf { it.isNotBlank() },
                    addr?.optString("state")?.takeIf { it.isNotBlank() }
                ).distinct()
                primary.take(2).joinToString(", ").takeIf { it.isNotBlank() }?.take(140)
                    ?: root.optString("name").takeIf { it.isNotBlank() }?.take(140)
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun forwardGeocode(
        locationName: String,
        language: AppLanguage
    ): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
            val geocoder = Geocoder(appContext, locale)
            val addresses = getAddressesFromName(geocoder, "$locationName, Bangladesh")
            val first = addresses.firstOrNull() ?: return@withContext null
            first.latitude to first.longitude
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.d(TAG, "Forward geocode unavailable: ${e.message}")
            null
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun getAddressesFromLocation(
        geocoder: Geocoder,
        lat: Double,
        lon: Double
    ): List<Address> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            }.orEmpty()
        }
        return geocoder.getFromLocation(lat, lon, 1).orEmpty()
    }

    @Suppress("DEPRECATION")
    private suspend fun getAddressesFromName(
        geocoder: Geocoder,
        query: String
    ): List<Address> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            }.orEmpty()
        }
        return geocoder.getFromLocationName(query, 1).orEmpty()
    }

    private fun formatAddressLabel(address: Address?): String? {
        if (address == null) return null
        val parts = listOfNotNull(
            address.subLocality?.takeIf { it.isNotBlank() },
            address.locality?.takeIf { it.isNotBlank() },
            address.subAdminArea?.takeIf { it.isNotBlank() },
            address.adminArea?.takeIf { it.isNotBlank() }
        ).distinct()
        return parts.take(2).joinToString(", ").takeIf { it.isNotBlank() }?.take(140)
    }

    private fun queryOverpassNearby(
        lat: Double,
        lon: Double,
        language: AppLanguage
    ): List<String> {
        val query = """
            [out:json][timeout:6];
            (
              node["shop"~"^(agrarian|farm|garden_centre|hardware|chemist|trade|seeds|fertilizer)$"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
              way["shop"~"^(agrarian|farm|garden_centre|hardware|chemist|trade|seeds|fertilizer)$"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
              node["amenity"="marketplace"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
              way["amenity"="marketplace"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
              node["office"~"^(government|agricultural)$"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
              way["office"~"^(government|agricultural)$"](around:$SEARCH_RADIUS_METERS,$lat,$lon);
            );
            out center 50;
        """.trimIndent()

        for (endpoint in OVERPASS_ENDPOINTS) {
            try {
                val body = FormBody.Builder()
                    .add("data", query)
                    .build()
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "HealthyCropping-Android/1.0")
                    .post(body)
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Overpass endpoint $endpoint returned HTTP ${response.code}")
                        return@use
                    }
                    val jsonText = response.body?.string().orEmpty()
                    if (jsonText.isNotBlank()) {
                        return parseOverpassResponse(jsonText, lat, lon, language)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Overpass lookup failed on $endpoint: ${e.message}")
            }
        }
        return emptyList()
    }

    companion object {
        private const val TAG = "NearbyLocatorService"
        private const val LOCATION_TIMEOUT_MS = 4_000L
        const val SEARCH_RADIUS_METERS = 12_000
        private const val MAX_PLACES_PER_CATEGORY = 6

        private val OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter"
        )

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .build()

        internal fun parseOverpassResponse(
            jsonText: String,
            originLat: Double,
            originLon: Double,
            language: AppLanguage
        ): List<String> {
            val root = try {
                JSONObject(jsonText)
            } catch (_: Exception) {
                return emptyList()
            }
            val elements = root.optJSONArray("elements") ?: return emptyList()

            data class Candidate(
                val name: String,
                val category: String,
                val distanceKm: Double,
                val lat: Double,
                val lon: Double
            )

            val agroPlaces = mutableListOf<Candidate>()
            val seenKeys = HashSet<String>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val tags = el.optJSONObject("tags") ?: continue
                val elLat = when {
                    el.has("lat") -> el.optDouble("lat", Double.NaN)
                    el.optJSONObject("center")?.has("lat") == true -> el.optJSONObject("center")!!.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val elLon = when {
                    el.has("lon") -> el.optDouble("lon", Double.NaN)
                    el.optJSONObject("center")?.has("lon") == true -> el.optJSONObject("center")!!.optDouble("lon", Double.NaN)
                    else -> Double.NaN
                }
                if (elLat.isNaN() || elLon.isNaN()) continue

                val amenity = tags.optString("amenity", "").lowercase()
                val shop = tags.optString("shop", "").lowercase()
                val office = tags.optString("office", "").lowercase()
                val rawName = when {
                    language == AppLanguage.BANGLA && tags.optString("name:bn", "").isNotBlank() ->
                        tags.optString("name:bn").trim()
                    tags.optString("name", "").isNotBlank() -> tags.optString("name").trim()
                    tags.optString("name:en", "").isNotBlank() -> tags.optString("name:en").trim()
                    else -> ""
                }

                val categoryLabel = when {
                    shop in setOf("agrarian", "farm", "seeds", "fertilizer", "garden_centre") ->
                        if (language == AppLanguage.BANGLA) "কৃষি/বীজ ও কীটনাশক দোকান" else "Agro / Seed & Pesticide Shop"
                    shop == "hardware" || shop == "trade" || shop == "chemist" ->
                        if (language == AppLanguage.BANGLA) "হার্ডওয়্যার/রাসায়নিক দোকান" else "Supply Store"
                    amenity == "marketplace" ->
                        if (language == AppLanguage.BANGLA) "স্থানীয় হাট/বাজার" else "Local Market / Bazaar"
                    office in setOf("government", "agricultural") -> {
                        val lower = rawName.lowercase()
                        val isRelevantGov = office == "agricultural" ||
                            lower.contains("agri") ||
                            lower.contains("krishi") ||
                            rawName.contains("কৃষি") ||
                            lower.contains("upazila") ||
                            rawName.contains("উপজেলা")
                        if (!isRelevantGov) continue
                        if (language == AppLanguage.BANGLA) "কৃষি / সরকারি অফিস" else "Agriculture / Upazila Office"
                    }
                    else -> continue
                }

                val displayName = rawName.ifBlank { categoryLabel }
                val dedupeKey = displayName.lowercase()
                if (!seenKeys.add(dedupeKey)) continue

                val distKm = haversineKm(originLat, originLon, elLat, elLon)
                agroPlaces.add(
                    Candidate(
                        name = displayName,
                        category = categoryLabel,
                        distanceKm = distKm,
                        lat = elLat,
                        lon = elLon
                    )
                )
            }

            return agroPlaces.sortedBy { it.distanceKm }
                .take(MAX_PLACES_PER_CATEGORY)
                .map { c ->
                    val distStr = formatDistance(c.distanceKm, language)
                    val cleanText = "${c.name} — ${c.category} ($distStr)".take(140)
                    "$cleanText|${String.format(Locale.US, "%.5f,%.5f", c.lat, c.lon)}"
                }
        }

        internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadiusKm = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadiusKm * c
        }

        private fun formatDistance(km: Double, language: AppLanguage): String {
            return if (km < 1.0) {
                val meters = (km * 1000).toInt().coerceAtLeast(10)
                if (language == AppLanguage.BANGLA) "$meters মি." else "${meters} m"
            } else {
                val formatted = String.format(Locale.US, "%.1f", km)
                if (language == AppLanguage.BANGLA) "$formatted কিমি" else "$formatted km"
            }
        }

        fun parseNearbyPlaceEntry(raw: String): NearbyPlaceEntry {
            val idx = raw.lastIndexOf('|')
            if (idx <= 0 || idx >= raw.lastIndex) {
                return NearbyPlaceEntry(displayText = raw.trim())
            }
            val display = raw.substring(0, idx).trim()
            val coords = raw.substring(idx + 1).split(',')
            val lat = coords.getOrNull(0)?.toDoubleOrNull()
            val lon = coords.getOrNull(1)?.toDoubleOrNull()
            return NearbyPlaceEntry(displayText = display, latitude = lat, longitude = lon)
        }

        fun buildMapsSearchUri(query: String, lat: Double?, lon: Double?): Uri {
            val encodedQuery = Uri.encode(query)
            return if (lat != null && lon != null) {
                Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedQuery)")
            } else {
                Uri.parse("geo:0,0?q=$encodedQuery")
            }
        }

        fun buildCategorySearchUri(query: String, lat: Double?, lon: Double?): Uri {
            val encodedQuery = Uri.encode(query)
            return if (lat != null && lon != null) {
                Uri.parse("geo:$lat,$lon?q=$encodedQuery")
            } else {
                Uri.parse("geo:0,0?q=$encodedQuery")
            }
        }
    }
}
