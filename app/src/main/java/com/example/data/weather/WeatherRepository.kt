package com.example.data.weather

import android.util.Log
import com.example.i18n.UiStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class WeatherRiskLevel {
    LOW,
    MODERATE,
    HIGH
}

data class DailyWeatherDay(
    val dateIso: String,
    val weatherCode: Int,
    val tempMinC: Double,
    val tempMaxC: Double,
    val rainProbPercent: Int,
    val precipitationMm: Double,
    val humidityMeanPercent: Int? = null
)

data class WeatherReport(
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val precipitationMm: Double,
    val rainProbPercent: Int,
    val weatherCode: Int,
    val riskLevel: WeatherRiskLevel,
    val spraySuitable: Boolean,
    val fetchedAtEpochMs: Long,
    val fromCache: Boolean = false,
    val dailyForecast: List<DailyWeatherDay> = emptyList(),
    val weatherWindow: List<DailyWeatherDay> = emptyList()
)

class WeatherRepository(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun fetchLiveWeather(
        latitude: Double,
        longitude: Double,
        locationLabel: String
    ): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val url = buildOpenMeteoUrl(latitude, longitude)
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Weather HTTP ${response.code}")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Empty weather response"))
                }
                val parsed = parseOpenMeteoJson(
                    jsonText = body,
                    latitude = latitude,
                    longitude = longitude,
                    locationLabel = locationLabel,
                    fetchedAtEpochMs = clockMs()
                ) ?: return@withContext Result.failure(
                    IllegalStateException("Malformed Open-Meteo JSON")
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

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()

        fun buildOpenMeteoUrl(latitude: Double, longitude: Double): String {
            val latStr = String.format(Locale.US, "%.4f", latitude.coerceIn(-89.9, 89.9))
            val lonStr = String.format(Locale.US, "%.4f", longitude.coerceIn(-180.0, 180.0))
            return "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latStr&longitude=$lonStr" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,rain,weather_code,wind_speed_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,relative_humidity_2m_mean" +
                "&timezone=auto&past_days=2&forecast_days=4"
        }

        fun computeCropWeatherRisk(
            humidityPercent: Int,
            precipitationMm: Double,
            rainProbPercent: Int,
            windSpeedKmh: Double
        ): Pair<WeatherRiskLevel, Boolean> {
            val spraySuitable = precipitationMm < 1.0 && rainProbPercent < 40 && windSpeedKmh <= 15.0
            val risk = when {
                humidityPercent >= 85 || precipitationMm >= 5.0 || rainProbPercent >= 70 ->
                    WeatherRiskLevel.HIGH
                humidityPercent >= 72 || precipitationMm >= 1.0 || rainProbPercent >= 40 || windSpeedKmh >= 18.0 ->
                    WeatherRiskLevel.MODERATE
                else -> WeatherRiskLevel.LOW
            }
            return risk to spraySuitable
        }

        fun parseOpenMeteoJson(
            jsonText: String,
            latitude: Double,
            longitude: Double,
            locationLabel: String,
            fetchedAtEpochMs: Long
        ): WeatherReport? {
            return try {
                val root = JSONObject(jsonText)
                val current = root.optJSONObject("current") ?: return null
                val temp = current.optDouble("temperature_2m", Double.NaN)
                if (temp.isNaN()) return null
                val apparent = current.optDouble("apparent_temperature", temp).let {
                    if (it.isNaN()) temp else it
                }
                val humidity = current.optInt("relative_humidity_2m", 65).coerceIn(0, 100)
                val precip = maxOf(
                    current.optDouble("precipitation", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    current.optDouble("rain", 0.0).takeIf { !it.isNaN() } ?: 0.0
                ).coerceAtLeast(0.0)
                val wind = (current.optDouble("wind_speed_10m", 0.0).takeIf { !it.isNaN() } ?: 0.0)
                    .coerceAtLeast(0.0)
                val code = current.optInt("weather_code", 0)

                val windowArr = parseDailyArray(root.optJSONObject("daily"))
                val currentDateIso = current.optString("time", "").trim().take(10)
                val todayIdx = when {
                    currentDateIso.length == 10 && windowArr.any { it.dateIso == currentDateIso } ->
                        windowArr.indexOfFirst { it.dateIso == currentDateIso }
                    windowArr.size >= 5 -> 2
                    else -> 0
                }
                val dailyArr = windowArr.drop(todayIdx).take(3)
                val todayRainProb = windowArr.getOrNull(todayIdx)?.rainProbPercent
                    ?: if (precip > 0.0) 70 else 10
                val (riskLevel, spraySuitable) = computeCropWeatherRisk(
                    humidityPercent = humidity,
                    precipitationMm = precip,
                    rainProbPercent = todayRainProb,
                    windSpeedKmh = wind
                )

                WeatherReport(
                    locationLabel = locationLabel.ifBlank { "Dhaka" },
                    latitude = latitude,
                    longitude = longitude,
                    temperatureC = temp,
                    apparentTemperatureC = apparent,
                    humidityPercent = humidity,
                    windSpeedKmh = wind,
                    precipitationMm = precip,
                    rainProbPercent = todayRainProb,
                    weatherCode = code,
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

        private fun parseDailyArray(daily: JSONObject?): List<DailyWeatherDay> {
            if (daily == null) return emptyList()
            val times = daily.optJSONArray("time") ?: return emptyList()
            val codes = daily.optJSONArray("weather_code")
            val maxTemps = daily.optJSONArray("temperature_2m_max")
            val minTemps = daily.optJSONArray("temperature_2m_min")
            val rainProbs = daily.optJSONArray("precipitation_probability_max")
            val rainSums = daily.optJSONArray("precipitation_sum")
            val humMeans = daily.optJSONArray("relative_humidity_2m_mean")

            return buildList {
                val count = minOf(times.length(), 6)
                for (i in 0 until count) {
                    val dateIso = times.optString(i, "").trim()
                    if (dateIso.isBlank()) continue
                    val maxT = maxTemps?.optDouble(i, 30.0)?.takeIf { !it.isNaN() } ?: 30.0
                    val minT = minTemps?.optDouble(i, 22.0)?.takeIf { !it.isNaN() } ?: 22.0
                    val wCode = codes?.optInt(i, 0) ?: 0
                    val rProb = (rainProbs?.optInt(i, 0) ?: 0).coerceIn(0, 100)
                    val rSum = (rainSums?.optDouble(i, 0.0)?.takeIf { !it.isNaN() } ?: 0.0)
                        .coerceAtLeast(0.0)
                    val humMean = if (humMeans != null && i < humMeans.length() && !humMeans.isNull(i)) {
                        humMeans.optInt(i, -1).takeIf { it in 0..100 }
                    } else null
                    add(
                        DailyWeatherDay(
                            dateIso = dateIso,
                            weatherCode = wCode,
                            tempMinC = minT,
                            tempMaxC = maxT,
                            rainProbPercent = rProb,
                            precipitationMm = rSum,
                            humidityMeanPercent = humMean
                        )
                    )
                }
            }
        }

        fun encodeReportJson(report: WeatherReport): String {
            fun encodeDays(days: List<DailyWeatherDay>): JSONArray = JSONArray().apply {
                days.forEach { d ->
                    put(
                        JSONObject().apply {
                            put("dateIso", d.dateIso)
                            put("code", d.weatherCode)
                            put("minC", d.tempMinC)
                            put("maxC", d.tempMaxC)
                            put("rainProb", d.rainProbPercent)
                            put("precipMm", d.precipitationMm)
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
                put("apparentC", report.apparentTemperatureC)
                put("humidity", report.humidityPercent)
                put("windKmh", report.windSpeedKmh)
                put("precipMm", report.precipitationMm)
                put("rainProb", report.rainProbPercent)
                put("code", report.weatherCode)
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
                                    weatherCode = d.optInt("code", 0),
                                    tempMinC = d.optDouble("minC", 22.0),
                                    tempMaxC = d.optDouble("maxC", 30.0),
                                    rainProbPercent = d.optInt("rainProb", 0),
                                    precipitationMm = d.optDouble("precipMm", 0.0),
                                    humidityMeanPercent = hMean
                                )
                            )
                        }
                    }
                }
                val daily = decodeDays(obj.optJSONArray("daily"))
                val window = decodeDays(obj.optJSONArray("window")).ifEmpty { daily }
                WeatherReport(
                    locationLabel = obj.optString("locationLabel", ""),
                    latitude = obj.optDouble("lat", DEFAULT_LAT),
                    longitude = obj.optDouble("lon", DEFAULT_LON),
                    temperatureC = obj.optDouble("tempC", 28.0),
                    apparentTemperatureC = obj.optDouble("apparentC", 28.0),
                    humidityPercent = obj.optInt("humidity", 70),
                    windSpeedKmh = obj.optDouble("windKmh", 5.0),
                    precipitationMm = obj.optDouble("precipMm", 0.0),
                    rainProbPercent = obj.optInt("rainProb", 0),
                    weatherCode = obj.optInt("code", 0),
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

        fun wmoConditionLabel(weatherCode: Int, strings: UiStrings): String = when (weatherCode) {
            0, 1 -> strings.weatherCondClear
            2, 3 -> strings.weatherCondCloudy
            45, 48 -> strings.weatherCondFog
            in 51..57 -> strings.weatherCondDrizzle
            in 61..67, in 80..82 -> strings.weatherCondRain
            in 95..99 -> strings.weatherCondStorm
            else -> strings.weatherCondCloudy
        }

        fun formatRoundedTemp(tempC: Double): Int = tempC.roundToInt()
    }
}
