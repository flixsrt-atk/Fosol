package com.example.data.location

import android.content.Context
import com.example.BuildConfig
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient and policy-compliant headers for all OpenStreetMap services
 * (map tiles, Overpass API, and Nominatim geocoding).
 *
 * Enforces https://operations.osmfoundation.org/policies/tiles/:
 * - Descriptive User-Agent with app name, version, and contact email placeholder
 * - Disk HTTP Cache honoring server Cache-Control / ETag / Expires headers
 * - Minimum 7-day cache fallback when upstream headers omit caching directives on GET
 * - Never sends no-cache / Pragma: no-cache directives
 */
object OsmHttpClientProvider {
    const val DEFAULT_TILE_MAX_AGE_SECONDS: Int = 7 * 24 * 60 * 60 // 7 days (604,800s)
    private const val DISK_CACHE_BYTES: Long = 32L * 1024L * 1024L

    @Volatile
    private var sharedInstance: OkHttpClient? = null

    internal fun sanitizeOsmContact(rawContact: String): String {
        val trimmed = rawContact.trim()
        if (trimmed.isBlank() ||
            trimmed.contains("example.org", ignoreCase = true) ||
            trimmed.contains("example.com", ignoreCase = true)
        ) {
            return "dev@healthycropping.app"
        }
        return trimmed
    }

    fun buildUserAgent(): String {
        val version = BuildConfig.VERSION_NAME.ifBlank { "1.0" }
        val contact = sanitizeOsmContact(BuildConfig.OSM_CONTACT_EMAIL)
        return "HealthyCropping/$version ($contact)"
    }

    fun buildReferer(): String {
        val appId = BuildConfig.APPLICATION_ID.ifBlank { "com.example" }
        return "https://$appId"
    }

    internal fun defaultFallbackCacheControlHeader(): String =
        "public, max-age=$DEFAULT_TILE_MAX_AGE_SECONDS"

    fun sharedClient(context: Context): OkHttpClient {
        sharedInstance?.let { return it }
        return synchronized(this) {
            sharedInstance ?: run {
                val cacheDir = File(context.applicationContext.cacheDir, "osm_http_cache")
                OkHttpClient.Builder()
                    .cache(Cache(cacheDir, DISK_CACHE_BYTES))
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(8, TimeUnit.SECONDS)
                    .writeTimeout(5, TimeUnit.SECONDS)
                    .addInterceptor { chain ->
                        val original = chain.request()
                        val reqBuilder = original.newBuilder()
                            .header("User-Agent", buildUserAgent())
                            .header("Referer", buildReferer())
                            .removeHeader("Pragma")
                        // Strip any accidental no-cache / no-store directives per OSM tile policy
                        val cc = original.header("Cache-Control")?.lowercase().orEmpty()
                        if (cc.contains("no-cache") || cc.contains("no-store")) {
                            reqBuilder.removeHeader("Cache-Control")
                        }
                        chain.proceed(reqBuilder.build())
                    }
                    .addNetworkInterceptor { chain ->
                        val req = chain.request()
                        val response = chain.proceed(req)
                        if (!response.header("X-Blocked").isNullOrBlank()) {
                            return@addNetworkInterceptor response.newBuilder()
                                .header("Cache-Control", "no-store, no-cache, max-age=0")
                                .build()
                        }
                        if (req.method.equals("GET", ignoreCase = true) && response.isSuccessful) {
                            val hasCacheControl = !response.header("Cache-Control").isNullOrBlank()
                            val hasExpires = !response.header("Expires").isNullOrBlank()
                            if (!hasCacheControl && !hasExpires) {
                                return@addNetworkInterceptor response.newBuilder()
                                    .header("Cache-Control", defaultFallbackCacheControlHeader())
                                    .build()
                            }
                        }
                        response
                    }
                    .build()
                    .also { sharedInstance = it }
            }
        }
    }
}
