package com.example.data.weather

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.location.OsmHttpClientProvider
import com.example.i18n.UiStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class WeatherRiskLevel {
    LOW,
    MODERATE,
    HIGH
}

data class DailyWeatherDay(
    val dateIso: String,
    val symbolCode: String,
    val tempMinC: Double,
    val tempMaxC: Double,
    val precipitationMm: Double,
    val humidityMeanPercent: Int? = null,
    val windSpeedMaxMs: Double = 0.0
)

data class WeatherReport(
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val humidityPercent: Int,
    val windSpeedMs: Double,
    val precipitationMm: Double,
    val symbolCode: String,
    val riskLevel: WeatherRiskLevel,
    val spraySuitable: Boolean,
    val fetchedAtEpochMs: Long,
    val fromCache: Boolean = false,
    val dailyForecast: List<DailyWeatherDay> = emptyList(),
    val weatherWindow: List<DailyWeatherDay> = emptyList()
)

class WeatherRepository(
    httpClient: OkHttpClient? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val clientProvider: () -> OkHttpClient = {
        httpClient ?: defaultHttpClient(cacheDir = null)
    }
) {
    private val resolvedHttpClient: OkHttpClient by lazy { clientProvider() }

    suspend fun fetchLiveWeather(
        latitude: Double,
        longitude: Double,
        locationLabel: String
    ): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val url = buildMetNorwayUrl(latitude, longitude)
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", buildUserAgent())
                .get()
                .build()
            resolvedHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Weather HTTP ${response.code}")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Empty weather response"))
                }
                val parsed = parseMetNorwayJson(
                    jsonText = body,
                    latitude = latitude,
                    longitude = longitude,
                    locationLabel = locationLabel,
                    fetchedAtEpochMs = clockMs()
                ) ?: return@withContext Result.failure(
                    IllegalStateException("Malformed MET Norway JSON")
                )
                Result.success(parsed)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Live weather fetch failed: ${e.message}")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "WeatherRepository"
        const val DEFAULT_LAT = 23.8103
        const val DEFAULT_LON = 90.4125
        const val CACHE_STALE_MS = 30 * 60 * 1000L
        const val MET_NORWAY_ENDPOINT = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
        const val MET_NORWAY_USER_AGENT_PREFIX = "HealthyCropping/1.1"
        const val SPRAY_MAX_WIND_MS = 4.2
        const val MODERATE_RISK_WIND_MS = 5.0
        const val HIGH_RISK_WIND_MS = 8.0
        private const val DISK_CACHE_BYTES: Long = 8L * 1024L * 1024L

        private val UTC_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
        private val DHAKA_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

        @Volatile
        private var sharedClient: OkHttpClient? = null

        fun create(context: Context): WeatherRepository {
            val appCtx = context.applicationContext
            return WeatherRepository(
                clientProvider = {
                    sharedClient ?: synchronized(this) {
                        sharedClient ?: defaultHttpClient(
                            cacheDir = File(appCtx.cacheDir, "met_norway_http_cache")
                        ).also { sharedClient = it }
                    }
                }
            )
        }

        fun buildUserAgent(contactEmail: String = BuildConfig.OSM_CONTACT_EMAIL): String {
            val contact = OsmHttpClientProvider.sanitizeOsmContact(contactEmail)
            return "$MET_NORWAY_USER_AGENT_PREFIX $contact"
        }

        fun defaultHttpClient(cacheDir: File?): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val original = chain.request()
                    val reqBuilder = original.newBuilder()
                        .header("User-Agent", buildUserAgent())
                        .removeHeader("Pragma")
                    val cc = original.header("Cache-Control")?.lowercase(Locale.US).orEmpty()
                    if (cc.contains("no-cache") || cc.contains("no-store")) {
                        reqBuilder.removeHeader("Cache-Control")
                    }
                    chain.proceed(reqBuilder.build())
                }
            if (cacheDir != null) {
                builder.cache(Cache(cacheDir, DISK_CACHE_BYTES))
            }
            return builder.build()
        }

        internal fun formatCoordinate(value: Double): String {
            return BigDecimal.valueOf(value)
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }

        fun buildMetNorwayUrl(latitude: Double, longitude: Double): String {
            val latStr = formatCoordinate(latitude.coerceIn(-89.9, 89.9))
            val lonStr = formatCoordinate(longitude.coerceIn(-180.0, 180.0))
            return "$MET_NORWAY_ENDPOINT?lat=$latStr&lon=$lonStr"
        }

        fun computeCropWeatherRisk(
            humidityPercent: Int,
            precipitationMm: Double,
            windSpeedMs: Double
        ): Pair<WeatherRiskLevel, Boolean> {
            val spraySuitable = precipitationMm < 1.0 && windSpeedMs <= SPRAY_MAX_WIND_MS
            val risk = when {
                humidityPercent >= 85 || precipitationMm >= 5.0 || windSpeedMs >= HIGH_RISK_WIND_MS ->
                    WeatherRiskLevel.HIGH
                humidityPercent >= 72 || precipitationMm >= 1.0 || windSpeedMs >= MODERATE_RISK_WIND_MS ->
                    WeatherRiskLevel.MODERATE
                else -> WeatherRiskLevel.LOW
            }
            return risk to spraySuitable
        }

        private data class ParsedStep(
            val dateIsoDhaka: String,
            val hourDhaka: Int,
            val tempC: Double,
            val humidityPct: Int,
            val windMs: Double,
            val precipMm: Double,
            val symbolCode: String
        )

        private fun parseIsoUtcEpochMs(rawTime: String): Long? {
            val trimmed = rawTime.trim()
            if (trimmed.isEmpty()) return null
            val normalized = when {
                trimmed.endsWith("Z") -> trimmed.dropLast(1) + "+0000"
                trimmed.matches(Regex(".*[+-]\\d{2}:\\d{2}$")) ->
                    trimmed.dropLast(3) + trimmed.takeLast(2)
                else -> trimmed
            }
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mmZ"
            )
            for (pattern in patterns) {
                try {
                    val parser = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = UTC_ZONE
                        isLenient = false
                    }
                    val parsed = parser.parse(normalized)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
            return null
        }

        fun parseMetNorwayJson(
            jsonText: String,
            latitude: Double,
            longitude: Double,
            locationLabel: String,
            fetchedAtEpochMs: Long
        ): WeatherReport? {
            return try {
                val root = JSONObject(jsonText)
                val properties = root.optJSONObject("properties") ?: return null
                val timeseries = properties.optJSONArray("timeseries") ?: return null
                if (timeseries.length() == 0) return null

                val dhakaDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = DHAKA_ZONE
                }
                val dhakaHourFmt = SimpleDateFormat("HH", Locale.US).apply {
                    timeZone = DHAKA_ZONE
                }

                val steps = buildList {
                    for (i in 0 until timeseries.length()) {
                        val entry = timeseries.optJSONObject(i) ?: continue
                        val epochMs = parseIsoUtcEpochMs(entry.optString("time", "")) ?: continue
                        val data = entry.optJSONObject("data") ?: continue
                        val instant = data.optJSONObject("instant")?.optJSONObject("details")
                            ?: continue

                        val temp = instant.optDouble("air_temperature", Double.NaN)
                        if (temp.isNaN()) continue
                        val humidity = instant.optDouble("relative_humidity", 65.0)
                            .let { if (it.isNaN()) 65.0 else it }
                            .roundToInt()
                            .coerceIn(0, 100)
                        val windMs = instant.optDouble("wind_speed", 0.0)
                            .let { if (it.isNaN()) 0.0 else it }
                            .coerceAtLeast(0.0)

                        // Use next_1_hours if present, else next_6_hours; never add both.
                        val periodObj = data.optJSONObject("next_1_hours")
                            ?: data.optJSONObject("next_6_hours")
                        val periodDetails = periodObj?.optJSONObject("details")
                        val periodSummary = periodObj?.optJSONObject("summary")
                        val precipMm = periodDetails?.optDouble("precipitation_amount", 0.0)
                            ?.let { if (it.isNaN()) 0.0 else it }
                            ?.coerceAtLeast(0.0)
                            ?: 0.0
                        val symbolCode = periodSummary?.optString("symbol_code", "")
                            ?.trim()
                            .orEmpty()
                            .ifBlank { "cloudy" }

                        val date = Date(epochMs)
                        val dateIsoDhaka = dhakaDateFmt.format(date)
                        val hourDhaka = dhakaHourFmt.format(date).toIntOrNull() ?: 12

                        add(
                            ParsedStep(
                                dateIsoDhaka = dateIsoDhaka,
                                hourDhaka = hourDhaka,
                                tempC = temp,
                                humidityPct = humidity,
                                windMs = windMs,
                                precipMm = precipMm,
                                symbolCode = symbolCode
                            )
                        )
                    }
                }

                if (steps.isEmpty()) return null
                val current = steps.first()

                val grouped = LinkedHashMap<String, MutableList<ParsedStep>>()
                steps.forEach { step ->
                    grouped.getOrPut(step.dateIsoDhaka) { mutableListOf() }.add(step)
                }

                val windowArr = grouped.entries.take(6).map { (dateIso, daySteps) ->
                    val minT = daySteps.minOf { it.tempC }
                    val maxT = daySteps.maxOf { it.tempC }
                    val totalRainMm = daySteps.sumOf { it.precipMm }
                    val meanHum = daySteps.map { it.humidityPct }.average().roundToInt().coerceIn(0, 100)
                    val maxWindMs = daySteps.maxOf { it.windMs }
                    val wettest = daySteps.maxByOrNull { it.precipMm }
                    val midday = daySteps.minByOrNull { abs(it.hourDhaka - 12) }
                    val symbol = if (wettest != null && wettest.precipMm > 0.0) {
                        wettest.symbolCode
                    } else {
                        midday?.symbolCode ?: daySteps.first().symbolCode
                    }
                    DailyWeatherDay(
                        dateIso = dateIso,
                        symbolCode = symbol,
                        tempMinC = minT,
                        tempMaxC = maxT,
                        precipitationMm = totalRainMm,
                        humidityMeanPercent = meanHum,
                        windSpeedMaxMs = maxWindMs
                    )
                }

                val dailyArr = windowArr.take(3)
                val (riskLevel, spraySuitable) = computeCropWeatherRisk(
                    humidityPercent = current.humidityPct,
                    precipitationMm = current.precipMm,
                    windSpeedMs = current.windMs
                )

                WeatherReport(
                    locationLabel = locationLabel.ifBlank { "Dhaka" },
                    latitude = latitude,
                    longitude = longitude,
                    temperatureC = current.tempC,
                    humidityPercent = current.humidityPct,
                    windSpeedMs = current.windMs,
                    precipitationMm = current.precipMm,
                    symbolCode = current.symbolCode,
                    riskLevel = riskLevel,
                    spraySuitable = spraySuitable,
                    fetchedAtEpochMs = fetchedAtEpochMs,
                    fromCache = false,
                    dailyForecast = dailyArr,
                    weatherWindow = windowArr
                )
            } catch (_: Exception) {
                null
            }
        }

        fun encodeReportJson(report: WeatherReport): String {
            fun encodeDays(days: List<DailyWeatherDay>): JSONArray = JSONArray().apply {
                days.forEach { d ->
                    put(
                        JSONObject().apply {
                            put("dateIso", d.dateIso)
                            put("symbol", d.symbolCode)
                            put("minC", d.tempMinC)
                            put("maxC", d.tempMaxC)
                            put("precipMm", d.precipitationMm)
                            put("windMaxMs", d.windSpeedMaxMs)
                            if (d.humidityMeanPercent != null) {
                                put("humidityMean", d.humidityMeanPercent)
                            }
                        }
                    )
                }
            }
            return JSONObject().apply {
                put("locationLabel", report.locationLabel)
                put("lat", report.latitude)
                put("lon", report.longitude)
                put("tempC", report.temperatureC)
                put("humidity", report.humidityPercent)
                put("windMs", report.windSpeedMs)
                put("precipMm", report.precipitationMm)
                put("symbol", report.symbolCode)
                put("risk", report.riskLevel.name)
                put("sprayOk", report.spraySuitable)
                put("fetchedAt", report.fetchedAtEpochMs)
                put("daily", encodeDays(report.dailyForecast))
                if (report.weatherWindow.isNotEmpty()) {
                    put("window", encodeDays(report.weatherWindow))
                }
            }.toString()
        }

        fun decodeReportJson(raw: String, asCache: Boolean = true): WeatherReport? {
            if (raw.isBlank()) return null
            return try {
                val obj = JSONObject(raw)
                val riskName = obj.optString("risk", WeatherRiskLevel.LOW.name)
                val risk = WeatherRiskLevel.entries.firstOrNull { it.name == riskName }
                    ?: WeatherRiskLevel.LOW
                fun decodeDays(arr: JSONArray?): List<DailyWeatherDay> = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val d = arr.optJSONObject(i) ?: continue
                            val hMean = if (d.has("humidityMean") && !d.isNull("humidityMean")) {
                                d.optInt("humidityMean", -1).takeIf { it in 0..100 }
                            } else null
                            add(
                                DailyWeatherDay(
                                    dateIso = d.optString("dateIso", ""),
                                    symbolCode = d.optString("symbol", "cloudy").ifBlank { "cloudy" },
                                    tempMinC = d.optDouble("minC", 22.0),
                                    tempMaxC = d.optDouble("maxC", 30.0),
                                    precipitationMm = d.optDouble("precipMm", 0.0),
                                    humidityMeanPercent = hMean,
                                    windSpeedMaxMs = d.optDouble("windMaxMs", 0.0)
                                        .let { if (it.isNaN()) 0.0 else it }
                                        .coerceAtLeast(0.0)
                                )
                            )
                        }
                    }
                }
                val windMs = when {
                    obj.has("windMs") && !obj.isNull("windMs") ->
                        obj.optDouble("windMs", 0.0).takeIf { !it.isNaN() }?.coerceAtLeast(0.0) ?: 0.0
                    obj.has("windKmh") && !obj.isNull("windKmh") ->
                        (obj.optDouble("windKmh", 0.0).takeIf { !it.isNaN() } ?: 0.0)
                            .coerceAtLeast(0.0) / 3.6
                    else -> 0.0
                }
                val daily = decodeDays(obj.optJSONArray("daily"))
                val window = decodeDays(obj.optJSONArray("window")).ifEmpty { daily }
                WeatherReport(
                    locationLabel = obj.optString("locationLabel", ""),
                    latitude = obj.optDouble("lat", DEFAULT_LAT),
                    longitude = obj.optDouble("lon", DEFAULT_LON),
                    temperatureC = obj.optDouble("tempC", 28.0),
                    humidityPercent = obj.optInt("humidity", 70),
                    windSpeedMs = windMs,
                    precipitationMm = obj.optDouble("precipMm", 0.0),
                    symbolCode = obj.optString("symbol", "cloudy").ifBlank { "cloudy" },
                    riskLevel = risk,
                    spraySuitable = obj.optBoolean("sprayOk", true),
                    fetchedAtEpochMs = obj.optLong("fetchedAt", 0L),
                    fromCache = asCache,
                    dailyForecast = daily,
                    weatherWindow = window
                )
            } catch (_: Exception) {
                null
            }
        }

        fun baseSymbolCode(symbolCode: String): String = symbolCode
            .trim()
            .lowercase(Locale.US)
            .removeSuffix("_day")
            .removeSuffix("_night")
            .removeSuffix("_polartwilight")

        fun symbolCodeLabel(symbolCode: String, strings: UiStrings): String {
            val base = baseSymbolCode(symbolCode)
            return when {
                base.isEmpty() -> strings.weatherCondCloudy
                base == "clearsky" || base == "fair" -> strings.weatherCondClear
                base == "partlycloudy" -> strings.weatherCondPartlyCloudy
                base == "cloudy" -> strings.weatherCondCloudy
                base == "fog" -> strings.weatherCondFog
                base.contains("thunder") -> strings.weatherCondStorm
                base.contains("snow") || base.contains("sleet") -> strings.weatherCondSnow
                base.contains("heavyrain") -> strings.weatherCondHeavyRain
                base.contains("lightrain") || base.contains("drizzle") -> strings.weatherCondDrizzle
                base.contains("rain") -> strings.weatherCondRain
                else -> strings.weatherCondCloudy
            }
        }

        fun formatRoundedTemp(tempC: Double): Int = tempC.roundToInt()
    }
}
