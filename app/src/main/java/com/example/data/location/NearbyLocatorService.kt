package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.net.toUri
import com.example.BuildConfig
import com.example.data.local.NearbyAgroCacheDao
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.i18n.AppLanguage
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationSnapshot(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val accuracyMeters: Float? = null,
    val isApproximate: Boolean = false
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

enum class LocationIssueReason {
    NONE,
    PERMISSION_DENIED,
    APPROXIMATE_PERMISSION_ONLY,
    SYSTEM_LOCATION_OFF,
    WEAK_OR_UNAVAILABLE_SIGNAL
}

data class NearbyPlacesSearchResult(
    val places: List<NearbyPlace> = emptyList(),
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isApproximateLocation: Boolean = false,
    val fromOfflineCache: Boolean = false,
    val usingFallbackOffices: Boolean = false,
    val cachedAtEpochMs: Long? = null,
    val locationIssue: LocationIssueReason = LocationIssueReason.NONE,
    val isSystemLocationEnabled: Boolean = true,
    val isApproximatePermissionOnly: Boolean = false
)

class NearbyLocatorService(
    context: Context,
    private val httpClient: OkHttpClient? = null,
    private val nearbyAgroCacheDao: NearbyAgroCacheDao? = null,
    private val remoteConfigProvider: () -> RemoteConfigSnapshot = { RemoteConfigRepository.shared().current() },
    private val nominatimMinIntervalMs: Long = NOMINATIM_MIN_INTERVAL_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val sleepFn: suspend (Long) -> Unit = { ms -> delay(ms) }
) {
    private val appContext = context.applicationContext
    private val resolvedHttpClient: OkHttpClient by lazy {
        httpClient ?: OsmHttpClientProvider.sharedClient(appContext)
    }
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(appContext) }
    private val reverseGeocodeCache = ConcurrentHashMap<String, String>()
    private val forwardGeocodeCache = ConcurrentHashMap<String, Pair<Double, Double>>()

    fun observeCachedNearby(userId: String): Flow<NearbyAgroCacheEntity?> =
        nearbyAgroCacheDao?.observeLatest(userId) ?: flowOf(null)

    fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun hasCoarseLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean =
        hasCoarseLocationPermission() || hasFineLocationPermission()

    fun isApproximateLocationOnly(): Boolean =
        hasCoarseLocationPermission() && !hasFineLocationPermission()

    fun isSystemLocationEnabled(): Boolean {
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    private fun isLocationConsideredApproximate(location: Location): Boolean {
        if (isApproximateLocationOnly()) return true
        return location.hasAccuracy() && location.accuracy > APPROXIMATE_ACCURACY_THRESHOLD_METERS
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
        if (!hasLocationPermission() || !isSystemLocationEnabled()) {
            return LocationSnapshot(locationLabel = cleanHint, isApproximate = true)
        }
        val location = getCurrentOrLastLocation(timeoutMs = LOCATION_TIMEOUT_MS) ?: return LocationSnapshot(
            locationLabel = cleanHint,
            isApproximate = true
        )
        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val approx = isLocationConsideredApproximate(location)
        val resolvedLabel = reverseGeocode(location.latitude, location.longitude, language)
            ?: cleanHint
        return LocationSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            locationLabel = resolvedLabel,
            accuracyMeters = accuracy,
            isApproximate = approx
        )
    }

    /**
     * Resolves coordinates + label for weather lookup using GPS if permitted, otherwise
     * forward-geocoding farm/district hints. Returns null coords if neither GPS nor hint geocodes.
     */
    suspend fun resolveCoordinatesForWeather(
        locationHint: String?,
        language: AppLanguage
    ): LocationSnapshot = withContext(Dispatchers.IO) {
        val cleanHint = locationHint?.trim()?.takeIf { it.isNotBlank() }?.take(140)
        if (hasLocationPermission() && isSystemLocationEnabled()) {
            val loc = getCurrentOrLastLocation(timeoutMs = WEATHER_LOCATION_TIMEOUT_MS)
            if (loc != null) {
                val acc = if (loc.hasAccuracy()) loc.accuracy else null
                val approx = isLocationConsideredApproximate(loc)
                val label = reverseGeocode(loc.latitude, loc.longitude, language) ?: cleanHint
                return@withContext LocationSnapshot(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    locationLabel = label,
                    accuracyMeters = acc,
                    isApproximate = approx
                )
            }
        }
        if (!cleanHint.isNullOrBlank()) {
            val geocoded = forwardGeocode(cleanHint, language)
            if (geocoded != null) {
                return@withContext LocationSnapshot(
                    latitude = geocoded.first,
                    longitude = geocoded.second,
                    locationLabel = cleanHint,
                    isApproximate = true
                )
            }
        }
        LocationSnapshot(locationLabel = cleanHint, isApproximate = true)
    }

    /**
     * Searches nearby pesticide stores, seed shops, Krishi offices, and local markets
     * within a configurable radius and caches structured results in Room.
     */
    suspend fun searchNearbyPlaces(
        radiusMeters: Int = DEFAULT_NEARBY_RADIUS_METERS,
        farmLocationHint: String?,
        language: AppLanguage,
        userId: String? = null,
        forceRefresh: Boolean = true,
        categories: Set<PlaceType> = PlaceType.entries.toSet()
    ): NearbyPlacesSearchResult = withContext(Dispatchers.IO) {
        val safeCats = categories.ifEmpty { PlaceType.entries.toSet() }
        val catsKey = categoriesKeyFor(safeCats)
        val cleanHint = farmLocationHint?.trim()?.takeIf { it.isNotBlank() }?.take(140)
        var lat: Double? = null
        var lon: Double? = null
        var approxLocation = false

        val hasPerm = hasLocationPermission()
        val approxPermOnly = isApproximateLocationOnly()
        val sysLocEnabled = isSystemLocationEnabled()
        var locationIssue = when {
            !hasPerm -> LocationIssueReason.PERMISSION_DENIED
            !sysLocEnabled -> LocationIssueReason.SYSTEM_LOCATION_OFF
            approxPermOnly -> LocationIssueReason.APPROXIMATE_PERMISSION_ONLY
            else -> LocationIssueReason.NONE
        }

        if (hasPerm && sysLocEnabled) {
            val loc = getCurrentOrLastLocation(timeoutMs = NEARBY_LOCATION_TIMEOUT_MS)
            if (loc != null) {
                lat = loc.latitude
                lon = loc.longitude
                val isCoarseReading = loc.hasAccuracy() && loc.accuracy > APPROXIMATE_ACCURACY_THRESHOLD_METERS
                approxLocation = approxPermOnly || isCoarseReading
                locationIssue = when {
                    approxPermOnly -> LocationIssueReason.APPROXIMATE_PERMISSION_ONLY
                    isCoarseReading -> LocationIssueReason.WEAK_OR_UNAVAILABLE_SIGNAL
                    else -> LocationIssueReason.NONE
                }
            } else {
                approxLocation = true
                locationIssue = if (approxPermOnly) {
                    LocationIssueReason.APPROXIMATE_PERMISSION_ONLY
                } else {
                    LocationIssueReason.WEAK_OR_UNAVAILABLE_SIGNAL
                }
            }
        } else {
            approxLocation = true
        }

        if ((lat == null || lon == null) && !cleanHint.isNullOrBlank()) {
            val geocoded = forwardGeocode(cleanHint, language)
            if (geocoded != null) {
                lat = geocoded.first
                lon = geocoded.second
                approxLocation = true
                if (locationIssue == LocationIssueReason.NONE) {
                    locationIssue = LocationIssueReason.WEAK_OR_UNAVAILABLE_SIGNAL
                }
            }
        }

        val cachedLatest = if (!userId.isNullOrBlank()) {
            runCatching { nearbyAgroCacheDao?.getLatest(userId) }.getOrNull()
        } else {
            null
        }

        if (lat == null || lon == null) {
            if (cachedLatest != null && cachedLatest.latitude != null && cachedLatest.longitude != null) {
                val cachedRich = cachedLatest.richPlacesList()
                    .filter { it.distanceMeters <= radiusMeters && it.type in safeCats }
                if (cachedRich.isNotEmpty()) {
                    return@withContext NearbyPlacesSearchResult(
                        places = cachedRich,
                        locationLabel = cachedLatest.locationLabel ?: cleanHint,
                        latitude = cachedLatest.latitude,
                        longitude = cachedLatest.longitude,
                        isApproximateLocation = cachedLatest.isApproximateLocation || approxLocation,
                        fromOfflineCache = true,
                        usingFallbackOffices = cachedRich.all { it.isFallbackReference },
                        cachedAtEpochMs = cachedLatest.cachedAtEpochMs,
                        locationIssue = locationIssue,
                        isSystemLocationEnabled = sysLocEnabled,
                        isApproximatePermissionOnly = approxPermOnly
                    )
                }
            }
            val offlineFallback = buildOfflineFallbackOffices(
                originLat = cachedLatest?.latitude,
                originLon = cachedLatest?.longitude,
                language = language,
                maxDistanceKm = 500.0
            )
            return@withContext NearbyPlacesSearchResult(
                places = offlineFallback,
                locationLabel = cleanHint ?: cachedLatest?.locationLabel,
                latitude = cachedLatest?.latitude,
                longitude = cachedLatest?.longitude,
                isApproximateLocation = true,
                fromOfflineCache = true,
                usingFallbackOffices = true,
                locationIssue = locationIssue,
                isSystemLocationEnabled = sysLocEnabled,
                isApproximatePermissionOnly = approxPermOnly
            )
        }

        val exactCacheKey = if (!userId.isNullOrBlank()) {
            NearbyAgroCacheEntity.buildCacheKey(userId, lat, lon, radiusMeters, catsKey)
        } else {
            null
        }
        val exactCached = if (exactCacheKey != null) {
            runCatching { nearbyAgroCacheDao?.getByCacheKey(exactCacheKey) }.getOrNull()
        } else {
            null
        }
        val candidateCache = exactCached ?: cachedLatest

        // Cache-first check: reuse fresh keyed/nearby Room cache within 2 km & 30 min TTL
        if (!forceRefresh && candidateCache != null) {
            val isSameKey = exactCached != null
            val catCompatible = isSameKey || candidateCache.categoriesKey == "ALL" || candidateCache.categoriesKey == catsKey
            val cacheLat = candidateCache.latitude
            val cacheLon = candidateCache.longitude
            val distKm = if (cacheLat != null && cacheLon != null) {
                haversineKm(lat, lon, cacheLat, cacheLon)
            } else {
                Double.MAX_VALUE
            }
            val ageMs = clockMs() - candidateCache.cachedAtEpochMs
            val cachedWithinRadius = candidateCache.richPlacesList()
                .filter {
                    it.type in safeCats && (isSameKey || it.distanceMeters <= radiusMeters || it.isFallbackReference)
                }
            if (catCompatible &&
                (isSameKey || distKm <= CACHE_REUSE_RADIUS_KM) &&
                ageMs in 0L..CACHE_FRESH_TTL_MS &&
                cachedWithinRadius.isNotEmpty()
            ) {
                return@withContext NearbyPlacesSearchResult(
                    places = cachedWithinRadius,
                    locationLabel = candidateCache.locationLabel ?: cleanHint,
                    latitude = lat,
                    longitude = lon,
                    isApproximateLocation = approxLocation,
                    fromOfflineCache = false,
                    usingFallbackOffices = cachedWithinRadius.all { it.isFallbackReference },
                    cachedAtEpochMs = candidateCache.cachedAtEpochMs,
                    locationIssue = locationIssue,
                    isSystemLocationEnabled = sysLocEnabled,
                    isApproximatePermissionOnly = approxPermOnly
                )
            }
        }

        val label = reverseGeocode(lat, lon, language) ?: cleanHint ?: candidateCache?.locationLabel
        val liveResult = queryOverpassNearbyRich(lat, lon, radiusMeters, language, safeCats)

        if (liveResult.isSuccess) {
            val rawLive = liveResult.getOrDefault(emptyList())
                .filter { it.type in safeCats }
            val mergedPlaces = mergeUpazilaOfficesIfNeeded(
                places = rawLive,
                originLat = lat,
                originLon = lon,
                radiusMeters = radiusMeters,
                categories = safeCats
            )
            val nowMs = clockMs()
            if (mergedPlaces.isNotEmpty()) {
                val hasLivePlaces = mergedPlaces.any { !it.isFallbackReference }
                if (!userId.isNullOrBlank()) {
                    val legacyStrings = mergedPlaces
                        .take(MAX_PLACES_PER_CATEGORY)
                        .map { toLegacyFormattedString(it, language) }
                    runCatching {
                        nearbyAgroCacheDao?.upsert(
                            NearbyAgroCacheEntity(
                                userId = userId,
                                locationLabel = label?.take(140),
                                latitude = lat,
                                longitude = lon,
                                placesJson = DiseaseKnowledgeCatalog.encodeStringArray(legacyStrings),
                                cachedAtEpochMs = nowMs,
                                richPlacesJson = encodeRichPlacesJson(mergedPlaces),
                                isApproximateLocation = approxLocation,
                                latBucket = LocationPrivacy.bucket2Decimals(lat),
                                lonBucket = LocationPrivacy.bucket2Decimals(lon),
                                radiusMeters = radiusMeters,
                                categoriesKey = catsKey
                            )
                        )
                    }
                }
                return@withContext NearbyPlacesSearchResult(
                    places = mergedPlaces,
                    locationLabel = label?.take(140),
                    latitude = lat,
                    longitude = lon,
                    isApproximateLocation = approxLocation,
                    fromOfflineCache = false,
                    usingFallbackOffices = !hasLivePlaces,
                    cachedAtEpochMs = nowMs,
                    locationIssue = locationIssue,
                    isSystemLocationEnabled = sysLocEnabled,
                    isApproximatePermissionOnly = approxPermOnly
                )
            }

            val cachedFallback = candidateCache?.richPlacesList()
                ?.filter { it.distanceMeters <= radiusMeters && it.type in safeCats }
                .orEmpty()
            if (cachedFallback.isNotEmpty()) {
                return@withContext NearbyPlacesSearchResult(
                    places = cachedFallback,
                    locationLabel = label?.take(140),
                    latitude = lat,
                    longitude = lon,
                    isApproximateLocation = approxLocation,
                    fromOfflineCache = true,
                    usingFallbackOffices = cachedFallback.all { it.isFallbackReference },
                    cachedAtEpochMs = candidateCache?.cachedAtEpochMs,
                    locationIssue = locationIssue,
                    isSystemLocationEnabled = sysLocEnabled,
                    isApproximatePermissionOnly = approxPermOnly
                )
            }

            val regionalFallback = buildOfflineFallbackOffices(
                originLat = lat,
                originLon = lon,
                language = language,
                maxDistanceKm = maxOf(radiusMeters / 1000.0 * 3.0, 120.0)
            )
            return@withContext NearbyPlacesSearchResult(
                places = regionalFallback,
                locationLabel = label?.take(140),
                latitude = lat,
                longitude = lon,
                isApproximateLocation = approxLocation,
                fromOfflineCache = false,
                usingFallbackOffices = true,
                locationIssue = locationIssue,
                isSystemLocationEnabled = sysLocEnabled,
                isApproximatePermissionOnly = approxPermOnly
            )
        }

        // Offline / Overpass failure fallback to cached Room places, then dae.gov.bd fallback state
        val cachedPlaces = candidateCache?.richPlacesList()
            ?.filter { it.distanceMeters <= radiusMeters && it.type in safeCats }
            .orEmpty()
        if (cachedPlaces.isNotEmpty()) {
            return@withContext NearbyPlacesSearchResult(
                places = cachedPlaces,
                locationLabel = label?.take(140),
                latitude = lat,
                longitude = lon,
                isApproximateLocation = approxLocation,
                fromOfflineCache = true,
                usingFallbackOffices = cachedPlaces.all { it.isFallbackReference },
                cachedAtEpochMs = candidateCache?.cachedAtEpochMs,
                locationIssue = locationIssue,
                isSystemLocationEnabled = sysLocEnabled,
                isApproximatePermissionOnly = approxPermOnly
            )
        }

        val fallbackOffices = buildOfflineFallbackOffices(
            originLat = lat,
            originLon = lon,
            language = language,
            maxDistanceKm = maxOf(radiusMeters / 1000.0 * 3.0, 120.0)
        )
        NearbyPlacesSearchResult(
            places = fallbackOffices,
            locationLabel = label?.take(140),
            latitude = lat,
            longitude = lon,
            isApproximateLocation = approxLocation,
            fromOfflineCache = true,
            usingFallbackOffices = true,
            locationIssue = locationIssue,
            isSystemLocationEnabled = sysLocEnabled,
            isApproximatePermissionOnly = approxPermOnly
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
        var approx = snapshot?.isApproximate ?: false

        if (lat == null || lon == null) {
            if (hasLocationPermission() && isSystemLocationEnabled()) {
                val loc = getCurrentOrLastLocation(timeoutMs = LOCATION_TIMEOUT_MS)
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    approx = isLocationConsideredApproximate(loc)
                }
            }
        }

        if ((lat == null || lon == null) && !label.isNullOrBlank()) {
            val geocoded = forwardGeocode(label, language)
            if (geocoded != null) {
                lat = geocoded.first
                lon = geocoded.second
                approx = true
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

        val richPlaces = mergeUpazilaOfficesIfNeeded(
            places = queryOverpassNearbyRich(lat, lon, SEARCH_RADIUS_METERS, language).getOrDefault(emptyList()),
            originLat = lat,
            originLon = lon,
            radiusMeters = SEARCH_RADIUS_METERS,
            categories = PlaceType.entries.toSet()
        )
        val agroPlaces = richPlaces.take(MAX_PLACES_PER_CATEGORY)
            .map { toLegacyFormattedString(it, language) }
        val report = NearbyContextReport(
            locationLabel = label?.take(140),
            latitude = lat,
            longitude = lon,
            nearbyAgroPlaces = agroPlaces,
            lookupAttemptedOnline = true
        )
        if (!userId.isNullOrBlank() && richPlaces.isNotEmpty()) {
            runCatching {
                nearbyAgroCacheDao?.upsert(
                    NearbyAgroCacheEntity(
                        userId = userId,
                        locationLabel = report.locationLabel,
                        latitude = report.latitude,
                        longitude = report.longitude,
                        placesJson = DiseaseKnowledgeCatalog.encodeStringArray(agroPlaces),
                        cachedAtEpochMs = clockMs(),
                        richPlacesJson = encodeRichPlacesJson(richPlaces),
                        isApproximateLocation = approx,
                        latBucket = LocationPrivacy.bucket2Decimals(lat),
                        lonBucket = LocationPrivacy.bucket2Decimals(lon),
                        radiusMeters = SEARCH_RADIUS_METERS,
                        categoriesKey = "ALL"
                    )
                )
            }
        }
        report
    }

    @SuppressLint("MissingPermission")
    private suspend fun getCurrentOrLastLocation(
        timeoutMs: Long = LOCATION_TIMEOUT_MS
    ): Location? {
        if (!hasLocationPermission() || !isSystemLocationEnabled()) return null
        return try {
            val hasFine = hasFineLocationPermission()
            val primaryPriority = if (hasFine) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }
            val granularity = if (hasFine) {
                Granularity.GRANULARITY_FINE
            } else {
                Granularity.GRANULARITY_COARSE
            }

            val candidates = mutableListOf<Location>()

            // Quick check for a very fresh, accurate cached fix from Play Services first
            val lastFused = withTimeoutOrNull(1_000L) {
                fusedClient.lastLocation.await()
            }
            if (lastFused != null) {
                candidates.add(lastFused)
                val age = locationAgeMs(lastFused)
                if (age <= FRESH_LAST_LOCATION_MAX_AGE_MS &&
                    lastFused.hasAccuracy() &&
                    lastFused.accuracy <= GOOD_ACCURACY_METERS
                ) {
                    return lastFused
                }
            }

            // Primary fresh location request with realistic cold-start duration
            val freshCts = CancellationTokenSource()
            val fresh = try {
                val request = CurrentLocationRequest.Builder()
                    .setPriority(primaryPriority)
                    .setGranularity(granularity)
                    .setMaxUpdateAgeMillis(60_000L)
                    .setDurationMillis(timeoutMs)
                    .build()
                withTimeoutOrNull(timeoutMs + 500L) {
                    fusedClient.getCurrentLocation(request, freshCts.token).await()
                }
            } finally {
                freshCts.cancel()
            }
            if (fresh != null) {
                candidates.add(fresh)
                if (!fresh.hasAccuracy() || fresh.accuracy <= APPROXIMATE_ACCURACY_THRESHOLD_METERS) {
                    return fresh
                }
            }

            // Live single-update fallback handles newly toggled GPS on Android 12-15 OEMs
            // where getCurrentLocation() can return null while the GNSS chipset initializes.
            if (hasFine && timeoutMs >= 6_000L) {
                val singleFix = requestSingleLocationUpdate(
                    priority = Priority.PRIORITY_HIGH_ACCURACY,
                    timeoutMs = 3_500L
                )
                if (singleFix != null) {
                    candidates.add(singleFix)
                    if (!singleFix.hasAccuracy() || singleFix.accuracy <= APPROXIMATE_ACCURACY_THRESHOLD_METERS) {
                        return singleFix
                    }
                }
            }

            // Balanced Wi-Fi/cell fallback when high-accuracy satellite lock is unavailable indoors
            if (hasFine) {
                val fallbackCts = CancellationTokenSource()
                val balanced = try {
                    val balancedRequest = CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                        .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
                        .setMaxUpdateAgeMillis(120_000L)
                        .setDurationMillis(3_000L)
                        .build()
                    withTimeoutOrNull(3_500L) {
                        fusedClient.getCurrentLocation(balancedRequest, fallbackCts.token).await()
                    }
                } finally {
                    fallbackCts.cancel()
                }
                if (balanced != null) candidates.add(balanced)
            }

            // Inspect Android LocationManager providers as a final backup
            candidates.addAll(getLastKnownLocationFromManager())

            chooseBestLocation(candidates)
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

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocationUpdate(
        priority: Int,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs + 400L) {
        suspendCancellableCoroutine { cont ->
            val request = LocationRequest.Builder(priority, 1_000L)
                .setMinUpdateIntervalMillis(500L)
                .setMaxUpdates(1)
                .setWaitForAccurateLocation(false)
                .setDurationMillis(timeoutMs)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    fusedClient.removeLocationUpdates(this)
                    if (cont.isActive) {
                        cont.resume(result.lastLocation)
                    }
                }
            }
            cont.invokeOnCancellation {
                fusedClient.removeLocationUpdates(callback)
            }
            try {
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                    .addOnFailureListener {
                        fusedClient.removeLocationUpdates(callback)
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownLocationFromManager(): List<Location> {
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return emptyList()
        val providers = buildList {
            if (hasFineLocationPermission()) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.PASSIVE_PROVIDER)
        }
        return providers.mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.getOrNull()
        }
    }

    private fun locationAgeMs(location: Location): Long {
        val elapsedNowNanos = runCatching { SystemClock.elapsedRealtimeNanos() }.getOrDefault(0L)
        val elapsedLocNanos = runCatching { location.elapsedRealtimeNanos }.getOrDefault(0L)
        if (elapsedNowNanos > 0L && elapsedLocNanos > 0L && elapsedNowNanos >= elapsedLocNanos) {
            return (elapsedNowNanos - elapsedLocNanos) / 1_000_000L
        }
        val now = clockMs()
        return if (location.time > 0L && now >= location.time) {
            now - location.time
        } else {
            Long.MAX_VALUE
        }
    }

    private fun chooseBestLocation(candidates: List<Location>): Location? {
        val acceptable = candidates.filter { locationAgeMs(it) <= ACCEPTABLE_LAST_LOCATION_MAX_AGE_MS }
        if (acceptable.isEmpty()) return null
        return acceptable.minWithOrNull { a, b ->
            val ageA = locationAgeMs(a)
            val ageB = locationAgeMs(b)
            val aFresh = ageA <= FRESH_LAST_LOCATION_MAX_AGE_MS
            val bFresh = ageB <= FRESH_LAST_LOCATION_MAX_AGE_MS
            when {
                aFresh && !bFresh && ageB > STALE_PENALTY_AGE_MS -> -1
                bFresh && !aFresh && ageA > STALE_PENALTY_AGE_MS -> 1
                else -> {
                    val accA = if (a.hasAccuracy()) a.accuracy else 9_999f
                    val accB = if (b.hasAccuracy()) b.accuracy else 9_999f
                    val accCmp = accA.compareTo(accB)
                    if (accCmp != 0) accCmp else ageA.compareTo(ageB)
                }
            }
        }
    }

    private suspend fun reverseGeocode(
        lat: Double,
        lon: Double,
        language: AppLanguage
    ): String? = withContext(Dispatchers.IO) {
        val cacheKey = String.format(Locale.US, "%.3f,%.3f|%s", lat, lon, language.code)
        reverseGeocodeCache[cacheKey]?.let { return@withContext it }

        if (Geocoder.isPresent()) {
            try {
                val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
                val geocoder = Geocoder(appContext, locale)
                val addresses = getAddressesFromLocation(geocoder, lat, lon)
                val formatted = formatAddressLabel(addresses.firstOrNull())
                if (!formatted.isNullOrBlank()) {
                    cacheReverseLabel(cacheKey, formatted)
                    return@withContext formatted
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.d(TAG, "Android Geocoder unavailable: ${e.message}")
            }
        }
        reverseGeocodeNominatim(lat, lon, language)?.also { resolved ->
            cacheReverseLabel(cacheKey, resolved)
        }
    }

    private suspend fun reverseGeocodeNominatim(
        lat: Double,
        lon: Double,
        language: AppLanguage
    ): String? {
        return try {
            awaitNominatimRateWindow()
            val langTag = if (language == AppLanguage.BANGLA) "bn,en" else "en,bn"
            val url = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=14&addressdetails=1&accept-language=%s",
                lat,
                lon,
                langTag
            )
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", buildOsmUserAgent())
                .header("Referer", buildOsmReferer())
                .get()
                .build()
            resolvedHttpClient.newCall(request).execute().use { response ->
                if (response.code == 429 || response.code == 403 || response.code == 418) {
                    Log.w(TAG, "Nominatim reverse rejected/throttled HTTP ${response.code}")
                    return null
                }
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
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun forwardGeocode(
        locationName: String,
        language: AppLanguage
    ): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        val clean = locationName.trim()
        if (clean.isEmpty()) return@withContext null
        val cacheKey = "${clean.lowercase(Locale.US)}|${language.code}"
        forwardGeocodeCache[cacheKey]?.let { return@withContext it }

        if (Geocoder.isPresent()) {
            try {
                val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
                val geocoder = Geocoder(appContext, locale)
                val addresses = getAddressesFromName(geocoder, "$clean, Bangladesh")
                val first = addresses.firstOrNull()
                if (first != null) {
                    val coords = first.latitude to first.longitude
                    cacheForwardCoords(cacheKey, coords)
                    return@withContext coords
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.d(TAG, "Forward geocode unavailable: ${e.message}")
            }
        }
        forwardGeocodeNominatim(clean, language)?.also { coords ->
            cacheForwardCoords(cacheKey, coords)
        }
    }

    private suspend fun forwardGeocodeNominatim(
        locationName: String,
        language: AppLanguage
    ): Pair<Double, Double>? {
        return try {
            awaitNominatimRateWindow()
            val langTag = if (language == AppLanguage.BANGLA) "bn,en" else "en,bn"
            val encodedQuery = Uri.encode("$locationName, Bangladesh")
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&countrycodes=bd&q=$encodedQuery&accept-language=$langTag"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", buildOsmUserAgent())
                .header("Referer", buildOsmReferer())
                .get()
                .build()
            resolvedHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                val arr = JSONArray(body)
                val first = arr.optJSONObject(0) ?: return null
                val lat = first.optString("lat", "").toDoubleOrNull() ?: return null
                val lon = first.optString("lon", "").toDoubleOrNull() ?: return null
                lat to lon
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun awaitNominatimRateWindow() {
        nominatimMutex.withLock {
            val now = clockMs()
            val elapsed = now - lastNominatimRequestMs
            if (lastNominatimRequestMs > 0L && elapsed < nominatimMinIntervalMs) {
                val waitMs = nominatimMinIntervalMs - elapsed
                sleepFn(waitMs)
            }
            lastNominatimRequestMs = clockMs()
        }
    }

    private fun cacheReverseLabel(key: String, label: String) {
        if (reverseGeocodeCache.size >= 128) reverseGeocodeCache.clear()
        reverseGeocodeCache[key] = label
    }

    private fun cacheForwardCoords(key: String, coords: Pair<Double, Double>) {
        if (forwardGeocodeCache.size >= 128) forwardGeocodeCache.clear()
        forwardGeocodeCache[key] = coords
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

    private suspend fun queryOverpassNearbyRich(
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        language: AppLanguage,
        categories: Set<PlaceType> = PlaceType.entries.toSet()
    ): Result<List<NearbyPlace>> = overpassMutex.withLock {
        val safeRadius = radiusMeters.coerceIn(1_000, 25_000)
        val query = buildOverpassQuery(lat, lon, safeRadius, categories)

        val overpassClient = resolvedHttpClient.newBuilder()
            .readTimeout(9, TimeUnit.SECONDS)
            .callTimeout(11, TimeUnit.SECONDS)
            .build()
        val endpoints = remoteConfigProvider().overpassEndpoints.ifEmpty { OVERPASS_ENDPOINTS }
        var lastError: Exception? = null
        endpoints.forEachIndexed { idx, endpoint ->
            try {
                val body = FormBody.Builder()
                    .add("data", query)
                    .build()
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", buildOsmUserAgent())
                    .header("Referer", buildOsmReferer())
                    .header("Accept", "application/json")
                    .post(body)
                    .build()
                var retryAfterMs: Long? = null
                overpassClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Overpass endpoint $endpoint returned HTTP ${response.code}")
                        lastError = IllegalStateException("Overpass HTTP ${response.code}")
                        if (response.code == 429 || response.code == 503 || response.code == 504) {
                            val headerSec = response.header("Retry-After")?.trim()?.toLongOrNull()
                            val expBackoffMs = (1_000L shl idx).coerceAtMost(8_000L)
                            retryAfterMs = headerSec?.let { (it * 1_000L).coerceIn(1_000L, 16_000L) } ?: expBackoffMs
                        }
                        return@use
                    }
                    val jsonText = response.body?.string().orEmpty()
                    if (jsonText.isNotBlank()) {
                        return@withLock Result.success(
                            parseOverpassRichResponse(jsonText, lat, lon, language)
                                .take(MAX_RICH_PLACES)
                        )
                    }
                }
                val delayMs = retryAfterMs
                if (delayMs != null && idx < endpoints.lastIndex) {
                    sleepFn(delayMs)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Overpass lookup failed on $endpoint: ${e.message}")
            }
        }
        Result.failure(lastError ?: IllegalStateException("Overpass unavailable"))
    }

    private fun mergeUpazilaOfficesIfNeeded(
        places: List<NearbyPlace>,
        originLat: Double,
        originLon: Double,
        radiusMeters: Int,
        categories: Set<PlaceType>
    ): List<NearbyPlace> {
        if (PlaceType.KRISHI_OFFICE !in categories) return places
        val existingOffices = places.filter { it.type == PlaceType.KRISHI_OFFICE }
        if (existingOffices.size >= 2) return places

        val upazilaMatches = UpazilaAgriOfficeCatalog.findNearest(
            context = appContext,
            originLat = originLat,
            originLon = originLon,
            limit = (2 - existingOffices.size).coerceAtLeast(1),
            maxDistanceKm = maxOf(radiusMeters / 1000.0 * 3.0, 80.0)
        )
        if (upazilaMatches.isEmpty()) return places

        val combined = places.toMutableList()
        upazilaMatches.forEach { candidate ->
            val duplicate = existingOffices.any { existing ->
                existing.name.equals(candidate.name, ignoreCase = true) ||
                    haversineKm(existing.latitude, existing.longitude, candidate.latitude, candidate.longitude) < 0.15
            }
            if (!duplicate) {
                combined.add(candidate)
            }
        }
        return combined.sortedBy { it.distanceMeters }
    }

    private fun buildOfflineFallbackOffices(
        originLat: Double?,
        originLon: Double?,
        language: AppLanguage,
        maxDistanceKm: Double
    ): List<NearbyPlace> {
        val upazila = UpazilaAgriOfficeCatalog.findNearest(
            context = appContext,
            originLat = originLat,
            originLon = originLon,
            limit = 4,
            maxDistanceKm = maxDistanceKm
        )
        val regional = FallbackDaeOfficeCatalog.findNearest(
            context = appContext,
            originLat = originLat,
            originLon = originLon,
            language = language,
            limit = 5,
            maxDistanceKm = maxDistanceKm
        )
        val seenNames = HashSet<String>()
        return (upazila + regional)
            .filter { seenNames.add(it.name.lowercase()) }
            .sortedBy { it.distanceMeters }
            .take(6)
    }

    companion object {
        private const val TAG = "NearbyLocatorService"
        private const val LOCATION_TIMEOUT_MS = 4_000L
        private const val WEATHER_LOCATION_TIMEOUT_MS = 6_000L
        private const val NEARBY_LOCATION_TIMEOUT_MS = 9_000L
        const val DEFAULT_NEARBY_RADIUS_METERS = 5_000
        const val SEARCH_RADIUS_METERS = 12_000
        private const val MAX_PLACES_PER_CATEGORY = 6
        private const val MAX_RICH_PLACES = 40
        private const val GOOD_ACCURACY_METERS = 150f
        private const val APPROXIMATE_ACCURACY_THRESHOLD_METERS = 500f
        private const val FRESH_LAST_LOCATION_MAX_AGE_MS = 2 * 60 * 1000L
        private const val STALE_PENALTY_AGE_MS = 5 * 60 * 1000L
        private const val ACCEPTABLE_LAST_LOCATION_MAX_AGE_MS = 30 * 60 * 1000L
        private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
        internal const val NOMINATIM_MIN_INTERVAL_MS = 1_100L
        internal const val CACHE_REUSE_RADIUS_KM = 2.0
        internal const val CACHE_FRESH_TTL_MS = 30 * 60 * 1000L

        private val nominatimMutex = Mutex()
        private val overpassMutex = Mutex()
        @Volatile
        private var lastNominatimRequestMs: Long = 0L

        internal fun resetNominatimRateLimiterForTest() {
            lastNominatimRequestMs = 0L
        }

        fun buildOsmUserAgent(): String = OsmHttpClientProvider.buildUserAgent()

        fun buildOsmReferer(): String = OsmHttpClientProvider.buildReferer()

        internal fun categoriesKeyFor(categories: Set<PlaceType>): String {
            val clean = categories.ifEmpty { PlaceType.entries.toSet() }
            return if (clean.size == PlaceType.entries.size) {
                "ALL"
            } else {
                clean.map { it.wireName }.sorted().joinToString(",")
            }
        }

        internal fun buildOverpassQuery(
            lat: Double,
            lon: Double,
            radiusMeters: Int,
            categories: Set<PlaceType> = PlaceType.entries.toSet()
        ): String {
            val safeCats = categories.ifEmpty { PlaceType.entries.toSet() }
            val safeRadius = radiusMeters.coerceIn(1_000, 25_000)
            val clauses = buildList {
                val includePesticide = PlaceType.PESTICIDE in safeCats
                val includeSeed = PlaceType.SEED in safeCats
                when {
                    includePesticide -> {
                        add("  node[\"shop\"~\"^(agrarian|farm|garden_centre|hardware|chemist|trade|seeds|fertilizer)\$\"](around:$safeRadius,$lat,$lon);")
                        add("  way[\"shop\"~\"^(agrarian|farm|garden_centre|hardware|chemist|trade|seeds|fertilizer)\$\"](around:$safeRadius,$lat,$lon);")
                    }
                    includeSeed -> {
                        add("  node[\"shop\"~\"^(seeds|agrarian|farm|garden_centre)\$\"](around:$safeRadius,$lat,$lon);")
                        add("  way[\"shop\"~\"^(seeds|agrarian|farm|garden_centre)\$\"](around:$safeRadius,$lat,$lon);")
                    }
                }
                if (PlaceType.MARKET in safeCats) {
                    add("  node[\"amenity\"=\"marketplace\"](around:$safeRadius,$lat,$lon);")
                    add("  way[\"amenity\"=\"marketplace\"](around:$safeRadius,$lat,$lon);")
                }
                if (PlaceType.KRISHI_OFFICE in safeCats) {
                    add("  node[\"office\"~\"^(government|agricultural)\$\"](around:$safeRadius,$lat,$lon);")
                    add("  way[\"office\"~\"^(government|agricultural)\$\"](around:$safeRadius,$lat,$lon);")
                }
            }
            return buildString {
                appendLine("[out:json][timeout:8];")
                appendLine("(")
                clauses.forEach { appendLine(it) }
                appendLine(");")
                append("out center 80;")
            }
        }

        private val OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"
        )

        internal fun parseOverpassRichResponse(
            jsonText: String,
            originLat: Double,
            originLon: Double,
            language: AppLanguage
        ): List<NearbyPlace> {
            val root = try {
                JSONObject(jsonText)
            } catch (_: Exception) {
                return emptyList()
            }
            val elements = root.optJSONArray("elements") ?: return emptyList()

            val agroPlaces = mutableListOf<NearbyPlace>()
            val seenKeys = HashSet<String>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val tags = el.optJSONObject("tags") ?: continue
                val elLat = when {
                    el.has("lat") -> el.optDouble("lat", Double.NaN)
                    el.optJSONObject("center")?.has("lat") == true ->
                        el.optJSONObject("center")!!.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val elLon = when {
                    el.has("lon") -> el.optDouble("lon", Double.NaN)
                    el.optJSONObject("center")?.has("lon") == true ->
                        el.optJSONObject("center")!!.optDouble("lon", Double.NaN)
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
                val lowerName = rawName.lowercase()

                val placeType = when {
                    shop == "seeds" -> PlaceType.SEED
                    shop in setOf("agrarian", "farm", "fertilizer", "garden_centre") -> {
                        val looksSeedOnly = (lowerName.contains("seed") || rawName.contains("বীজ")) &&
                            !lowerName.contains("pesticide") &&
                            !lowerName.contains("fertilizer") &&
                            !rawName.contains("কীটনাশক") &&
                            !rawName.contains("সার")
                        if (looksSeedOnly) PlaceType.SEED else PlaceType.PESTICIDE
                    }
                    shop in setOf("hardware", "trade", "chemist") -> PlaceType.PESTICIDE
                    amenity == "marketplace" -> PlaceType.MARKET
                    office in setOf("government", "agricultural") -> {
                        val isRelevantGov = office == "agricultural" ||
                            lowerName.contains("agri") ||
                            lowerName.contains("krishi") ||
                            rawName.contains("কৃষি") ||
                            lowerName.contains("upazila") ||
                            rawName.contains("উপজেলা")
                        if (!isRelevantGov) continue
                        PlaceType.KRISHI_OFFICE
                    }
                    else -> continue
                }

                val fallbackTitle = defaultCategoryLabel(placeType, language)
                val displayName = rawName.ifBlank { fallbackTitle }
                val dedupeKey = "${displayName.lowercase()}|${placeType.wireName}"
                if (!seenKeys.add(dedupeKey)) continue

                val distKm = haversineKm(originLat, originLon, elLat, elLon)
                val distanceMeters = (distKm * 1000.0).roundToInt().coerceAtLeast(10)
                val rawId = el.optString("id", "").ifBlank {
                    String.format(Locale.US, "%.5f_%.5f_%s", elLat, elLon, placeType.wireName)
                }

                agroPlaces.add(
                    NearbyPlace(
                        id = rawId,
                        name = displayName,
                        type = placeType,
                        latitude = elLat,
                        longitude = elLon,
                        distanceMeters = distanceMeters,
                        address = extractOsmAddress(tags),
                        phone = extractOsmPhone(tags)
                    )
                )
            }

            return agroPlaces.sortedBy { it.distanceMeters }
        }

        internal fun parseOverpassResponse(
            jsonText: String,
            originLat: Double,
            originLon: Double,
            language: AppLanguage
        ): List<String> {
            return parseOverpassRichResponse(jsonText, originLat, originLon, language)
                .take(MAX_PLACES_PER_CATEGORY)
                .map { toLegacyFormattedString(it, language) }
        }

        private fun toLegacyFormattedString(place: NearbyPlace, language: AppLanguage): String {
            val categoryLabel = defaultCategoryLabel(place.type, language)
            val distStr = formatDistanceMeters(place.distanceMeters, language)
            val cleanText = "${place.name} - $categoryLabel ($distStr)".take(140)
            return "$cleanText|${String.format(Locale.US, "%.5f,%.5f", place.latitude, place.longitude)}"
        }

        private fun defaultCategoryLabel(type: PlaceType, language: AppLanguage): String =
            if (language == AppLanguage.BANGLA) {
                when (type) {
                    PlaceType.PESTICIDE -> "কৃষি/কীটনাশক ও সার দোকান"
                    PlaceType.SEED -> "বীজ ভাণ্ডার"
                    PlaceType.KRISHI_OFFICE -> "কৃষি / সরকারি অফিস"
                    PlaceType.MARKET -> "স্থানীয় হাট/বাজার"
                }
            } else {
                when (type) {
                    PlaceType.PESTICIDE -> "Agro / Pesticide & Supply Shop"
                    PlaceType.SEED -> "Seed Store"
                    PlaceType.KRISHI_OFFICE -> "Agriculture / Upazila Office"
                    PlaceType.MARKET -> "Local Market / Bazaar"
                }
            }

        private fun extractOsmAddress(tags: JSONObject): String? {
            val full = tags.optString("addr:full", "").trim()
            if (full.isNotBlank()) return full.take(140)
            val parts = listOfNotNull(
                tags.optString("addr:housename", "").trim().takeIf { it.isNotBlank() },
                tags.optString("addr:street", "").trim().takeIf { it.isNotBlank() },
                tags.optString("addr:suburb", "").trim().takeIf { it.isNotBlank() },
                tags.optString("addr:city", "").trim().takeIf { it.isNotBlank() },
                tags.optString("addr:district", "").trim().takeIf { it.isNotBlank() }
            ).distinct()
            return parts.take(3).joinToString(", ").takeIf { it.isNotBlank() }?.take(140)
        }

        private fun extractOsmPhone(tags: JSONObject): String? {
            val candidates = listOf(
                tags.optString("phone", ""),
                tags.optString("contact:phone", ""),
                tags.optString("mobile", ""),
                tags.optString("contact:mobile", "")
            )
            return candidates
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                ?.take(40)
        }

        fun encodeRichPlacesJson(places: List<NearbyPlace>): String {
            val arr = JSONArray()
            places.forEach { p ->
                val obj = JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("type", p.type.wireName)
                    put("lat", p.latitude)
                    put("lon", p.longitude)
                    put("distM", p.distanceMeters)
                    if (!p.address.isNullOrBlank()) put("addr", p.address)
                    if (!p.phone.isNullOrBlank()) put("phone", p.phone)
                    if (p.isFallbackReference) put("fallbackRef", true)
                    if (!p.sourceLabel.isNullOrBlank()) put("source", p.sourceLabel)
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun decodeRichPlacesJson(rawJson: String): List<NearbyPlace> {
            if (rawJson.isBlank() || rawJson == "[]") return emptyList()
            return try {
                val arr = JSONArray(rawJson)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val lat = obj.optDouble("lat", Double.NaN)
                        val lon = obj.optDouble("lon", Double.NaN)
                        val id = obj.optString("id", "").ifBlank { "place_$i" }
                        val name = obj.optString("name", "").trim()
                        if (lat.isNaN() || lon.isNaN() || name.isBlank()) continue
                        val address = obj.optString("addr", "").takeIf { it.isNotBlank() }
                        val phone = obj.optString("phone", "").takeIf { it.isNotBlank() }
                        val isFallback = obj.optBoolean("fallbackRef", false)
                        val sourceLabel = obj.optString("source", "").takeIf { it.isNotBlank() }
                        val hasPlaceholder = listOfNotNull(id, name, address, phone, sourceLabel)
                            .any { com.example.data.model.RecommendedProduct.containsPlaceholderMarker(it) }
                        if (hasPlaceholder || (isFallback && phone.isNullOrBlank())) continue
                        add(
                            NearbyPlace(
                                id = id,
                                name = name,
                                type = PlaceType.fromWire(obj.optString("type", "")),
                                latitude = lat,
                                longitude = lon,
                                distanceMeters = obj.optInt("distM", 0).coerceAtLeast(0),
                                address = address,
                                phone = phone,
                                isFallbackReference = isFallback,
                                sourceLabel = sourceLabel
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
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

        fun formatDistanceMeters(distanceMeters: Int, language: AppLanguage): String {
            return if (distanceMeters < 1000) {
                val m = distanceMeters.coerceAtLeast(10)
                if (language == AppLanguage.BANGLA) "$m মি." else "$m m"
            } else {
                val formatted = String.format(Locale.US, "%.1f", distanceMeters / 1000.0)
                if (language == AppLanguage.BANGLA) "$formatted কিমি" else "$formatted km"
            }
        }

        fun parseNearbyPlaceEntry(raw: String): NearbyPlaceEntry {
            val idx = raw.lastIndexOf('|')
            if (idx <= 0 || idx >= raw.lastIndex) {
                return NearbyPlaceEntry(displayText = raw.trim().replace('—', '-'))
            }
            val display = raw.substring(0, idx).trim().replace('—', '-')
            val coords = raw.substring(idx + 1).split(',')
            val lat = coords.getOrNull(0)?.toDoubleOrNull()
            val lon = coords.getOrNull(1)?.toDoubleOrNull()
            return NearbyPlaceEntry(displayText = display, latitude = lat, longitude = lon)
        }

        fun buildMapsSearchUri(query: String, lat: Double?, lon: Double?): Uri {
            val encodedQuery = Uri.encode(query)
            return if (lat != null && lon != null) {
                "geo:$lat,$lon?q=$lat,$lon($encodedQuery)".toUri()
            } else {
                "geo:0,0?q=$encodedQuery".toUri()
            }
        }

        fun buildCategorySearchUri(query: String, lat: Double?, lon: Double?): Uri {
            val encodedQuery = Uri.encode(query)
            return if (lat != null && lon != null) {
                "geo:$lat,$lon?q=$encodedQuery".toUri()
            } else {
                "geo:0,0?q=$encodedQuery".toUri()
            }
        }

        fun buildMapsPlaceIntent(place: NearbyPlace): Pair<Intent, Uri> {
            val encodedName = Uri.encode(place.name)
            val geoUri = "geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}($encodedName)".toUri()
            val primaryIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return primaryIntent to geoUri
        }

        fun buildMapsPlaceWebUri(place: NearbyPlace): Uri =
            "https://www.google.com/maps/search/?api=1&query=${place.latitude},${place.longitude}".toUri()

        fun buildMapsNavigateIntent(place: NearbyPlace): Pair<Intent, Uri> {
            val navUri = "google.navigation:q=${place.latitude},${place.longitude}".toUri()
            val fallbackGeoUri = buildMapsSearchUri(place.name, place.latitude, place.longitude)
            val primaryIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return primaryIntent to fallbackGeoUri
        }

        fun buildMapsNavigateWebUri(place: NearbyPlace): Uri =
            "https://www.google.com/maps/dir/?api=1&destination=${place.latitude},${place.longitude}".toUri()

        fun buildMapsQueryIntent(query: String, lat: Double?, lon: Double?): Pair<Intent, Uri> {
            val geoUri = buildCategorySearchUri(query, lat, lon)
            val primaryIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val webFallbackUri = if (lat != null && lon != null) {
                "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}&center=$lat,$lon".toUri()
            } else {
                "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}".toUri()
            }
            return primaryIntent to webFallbackUri
        }

        fun launchMapsIntent(
            context: Context,
            primaryIntent: Intent,
            fallbackUri: Uri,
            webFallbackUri: Uri? = null
        ) {
            if (tryStartActivity(context, primaryIntent)) return
            val genericIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, genericIntent)) return
            if (webFallbackUri != null && webFallbackUri != fallbackUri) {
                val webIntent = Intent(Intent.ACTION_VIEW, webFallbackUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartActivity(context, webIntent)
            }
        }

        private fun tryStartActivity(context: Context, intent: Intent): Boolean {
            return try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        }
    }
}
