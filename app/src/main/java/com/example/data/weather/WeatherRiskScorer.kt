package com.example.data.weather

import android.content.Context
import android.util.Log
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage
import org.json.JSONObject
import kotlin.math.roundToInt

data class WeatherRiskRule(
    val id: String,
    val crops: List<String>,
    val diseases: List<String>,
    val minTempC: Double?,
    val maxTempC: Double?,
    val minHumidityPct: Int?,
    val minRainMm: Double?,
    val minRainProbPct: Int?,
    val weight: Int,
    val noteBn: String = "",
    val noteEn: String = ""
)

data class WeatherRiskAssessment(
    val score: Int,
    val riskLevel: WeatherRiskLevel,
    val spraySuitable: Boolean,
    val matchedRuleIds: List<String>,
    val topNoteBn: String?,
    val topNoteEn: String?
)

object WeatherRiskScorer {
    private const val TAG = "WeatherRiskScorer"
    private const val ASSET_NAME = "weather_risk_rules.json"

    @Volatile
    private var cachedRules: List<WeatherRiskRule>? = null

    private val defaultFallbackRules: List<WeatherRiskRule> = listOf(
        WeatherRiskRule(
            id = "rice_blast_window",
            crops = listOf("RICE"),
            diseases = listOf("blast", "ব্লাস্ট"),
            minTempC = 19.0,
            maxTempC = 30.0,
            minHumidityPct = 78,
            minRainMm = 0.5,
            minRainProbPct = 45,
            weight = 26,
            noteBn = "ধানের ব্লাস্ট অনুকূল আর্দ্র ও মাঝারি তাপমাত্রা",
            noteEn = "Conducive temperature & humidity window for rice blast"
        ),
        WeatherRiskRule(
            id = "potato_veg_late_blight",
            crops = listOf("POTATO", "VEGETABLES"),
            diseases = listOf("blight", "ধসা", "মড়ক"),
            minTempC = 10.0,
            maxTempC = 25.0,
            minHumidityPct = 80,
            minRainMm = 0.5,
            minRainProbPct = 40,
            weight = 28,
            noteBn = "ঠান্ডা ও আর্দ্র আবহাওয়ায় ধসা রোগের ঝুঁকি",
            noteEn = "Cool humid window favors blight"
        ),
        WeatherRiskRule(
            id = "wheat_rust_blast",
            crops = listOf("WHEAT"),
            diseases = listOf("rust", "blast", "মরিচা", "ব্লাস্ট"),
            minTempC = 15.0,
            maxTempC = 29.0,
            minHumidityPct = 75,
            minRainMm = 1.0,
            minRainProbPct = 45,
            weight = 25
        ),
        WeatherRiskRule(
            id = "general_high_humidity_fungal",
            crops = listOf("*"),
            diseases = emptyList(),
            minTempC = 12.0,
            maxTempC = 36.0,
            minHumidityPct = 82,
            minRainMm = 2.0,
            minRainProbPct = 55,
            weight = 20
        ),
        WeatherRiskRule(
            id = "general_moderate_moisture",
            crops = listOf("*"),
            diseases = emptyList(),
            minTempC = 10.0,
            maxTempC = 38.0,
            minHumidityPct = 72,
            minRainMm = 0.5,
            minRainProbPct = 35,
            weight = 12
        )
    )

    fun loadRules(context: Context?): List<WeatherRiskRule> {
        cachedRules?.let { return it }
        if (context == null) return defaultFallbackRules
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(ASSET_NAME)
                .bufferedReader()
                .use { it.readText() }
            parseRulesJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed loading $ASSET_NAME", err)
        }.getOrNull().orEmpty()
        if (parsed.isNotEmpty()) {
            cachedRules = parsed
            return parsed
        }
        return defaultFallbackRules
    }

    fun parseRulesJson(jsonText: String): List<WeatherRiskRule> {
        if (jsonText.isBlank()) return emptyList()
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("rules") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                val crops = buildList {
                    val cArr = obj.optJSONArray("crops")
                    if (cArr != null) {
                        for (j in 0 until cArr.length()) {
                            cArr.optString(j).trim().uppercase().takeIf { it.isNotEmpty() }?.let(::add)
                        }
                    }
                }.ifEmpty { listOf("*") }
                val diseases = buildList {
                    val dArr = obj.optJSONArray("diseases")
                    if (dArr != null) {
                        for (j in 0 until dArr.length()) {
                            dArr.optString(j).trim().lowercase().takeIf { it.isNotEmpty() }?.let(::add)
                        }
                    }
                }
                add(
                    WeatherRiskRule(
                        id = id,
                        crops = crops,
                        diseases = diseases,
                        minTempC = obj.optDouble("minTempC", Double.NaN).takeIf { !it.isNaN() },
                        maxTempC = obj.optDouble("maxTempC", Double.NaN).takeIf { !it.isNaN() },
                        minHumidityPct = if (obj.has("minHumidityPct") && !obj.isNull("minHumidityPct")) {
                            obj.optInt("minHumidityPct", -1).takeIf { it in 0..100 }
                        } else null,
                        minRainMm = obj.optDouble("minRainMm", Double.NaN).takeIf { !it.isNaN() },
                        minRainProbPct = if (obj.has("minRainProbPct") && !obj.isNull("minRainProbPct")) {
                            obj.optInt("minRainProbPct", -1).takeIf { it in 0..100 }
                        } else null,
                        weight = obj.optInt("weight", 15).coerceIn(1, 50),
                        noteBn = obj.optString("noteBn").trim(),
                        noteEn = obj.optString("noteEn").trim()
                    )
                )
            }
        }
    }

    /**
     * Backward-compatible scoring helper used across UI, workers, and Phase 4 tests.
     */
    fun scoreFarmRisk(
        report: WeatherReport,
        farm: FarmRecord?,
        recentSevereCount: Int = 0,
        openPlansCount: Int = 0
    ): Pair<WeatherRiskLevel, Boolean> {
        val assessment = scoreFarmRiskWithRules(
            report = report,
            farm = farm,
            rules = cachedRules ?: defaultFallbackRules,
            recentSevereCount = recentSevereCount,
            openPlansCount = openPlansCount
        )
        return assessment.riskLevel to assessment.spraySuitable
    }

    fun scoreFarmRiskDetailed(
        context: Context?,
        report: WeatherReport,
        farm: FarmRecord?,
        recentSevereCount: Int = 0,
        openPlansCount: Int = 0,
        activeDiseaseHints: List<String> = emptyList()
    ): WeatherRiskAssessment = scoreFarmRiskWithRules(
        report = report,
        farm = farm,
        rules = loadRules(context),
        recentSevereCount = recentSevereCount,
        openPlansCount = openPlansCount,
        activeDiseaseHints = activeDiseaseHints
    )

    /**
     * Pure rule-driven scorer operating over the [today-2, today+3] weather window (falling back
     * to [WeatherReport.dailyForecast] and current conditions when window days are empty).
     * Normalized to 0..100: LOW < 40, MODERATE 40..69, HIGH >= 70.
     */
    fun scoreFarmRiskWithRules(
        report: WeatherReport,
        farm: FarmRecord?,
        rules: List<WeatherRiskRule>,
        recentSevereCount: Int = 0,
        openPlansCount: Int = 0,
        activeDiseaseHints: List<String> = emptyList()
    ): WeatherRiskAssessment {
        val (_, spraySuitable) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = report.humidityPercent,
            precipitationMm = report.precipitationMm,
            rainProbPercent = report.rainProbPercent,
            windSpeedKmh = report.windSpeedKmh
        )

        val windowDays = report.weatherWindow.ifEmpty { report.dailyForecast }
        val peakHumidity = maxOf(
            report.humidityPercent,
            windowDays.maxOfOrNull { it.humidityMeanPercent ?: 0 } ?: 0
        )
        val totalWindowRainMm = report.precipitationMm + windowDays.sumOf { it.precipitationMm }
        val peakDailyRainMm = maxOf(
            report.precipitationMm,
            windowDays.maxOfOrNull { it.precipitationMm } ?: 0.0
        )
        val peakRainProb = maxOf(
            report.rainProbPercent,
            windowDays.maxOfOrNull { it.rainProbPercent } ?: 0
        )

        // 1) Baseline atmospheric exposure across the window (0..45 pts)
        var rawPoints = 0.0
        rawPoints += when {
            peakHumidity >= 85 -> 20.0
            peakHumidity >= 75 -> 12.0
            peakHumidity >= 65 -> 5.0
            else -> 0.0
        }
        rawPoints += when {
            peakDailyRainMm >= 5.0 || totalWindowRainMm >= 12.0 -> 15.0
            peakDailyRainMm >= 1.5 || totalWindowRainMm >= 4.0 -> 9.0
            peakDailyRainMm >= 0.4 -> 4.0
            else -> 0.0
        }
        rawPoints += when {
            peakRainProb >= 70 -> 10.0
            peakRainProb >= 45 -> 6.0
            else -> 0.0
        }

        // 2) Crop + weather window rule matching from weather_risk_rules.json (0..45 pts)
        val cropKey = farm?.cropEnum()?.wireName
        val loweredHints = activeDiseaseHints.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val matchedRules = mutableListOf<WeatherRiskRule>()

        for (rule in rules) {
            val cropApplies = "*" in rule.crops || (cropKey != null && cropKey in rule.crops)
            if (!cropApplies) continue

            val matchesCurrent = matchesDayMetrics(
                rule = rule,
                minTempC = report.temperatureC,
                maxTempC = report.temperatureC,
                humidityPct = report.humidityPercent,
                rainMm = report.precipitationMm,
                rainProbPct = report.rainProbPercent
            )
            val matchesWindow = windowDays.any { day ->
                matchesDayMetrics(
                    rule = rule,
                    minTempC = day.tempMinC,
                    maxTempC = day.tempMaxC,
                    humidityPct = day.humidityMeanPercent ?: report.humidityPercent,
                    rainMm = day.precipitationMm,
                    rainProbPct = day.rainProbPercent
                )
            }
            if (matchesCurrent || matchesWindow) {
                matchedRules += rule
            }
        }

        val rulePoints = matchedRules.sumOf { rule ->
            val diseaseBoost = if (
                loweredHints.isNotEmpty() &&
                rule.diseases.any { d -> loweredHints.any { h -> h.contains(d) || d.contains(h) } }
            ) 6 else 0
            rule.weight + diseaseBoost
        }.coerceAtMost(45)
        rawPoints += rulePoints

        // 3) Farm stage & recent severity amplifiers (0..15 pts)
        val stage = farm?.growthStageEnum() ?: GrowthStage.UNKNOWN
        if ((stage == GrowthStage.FLOWERING || stage == GrowthStage.FRUITING || stage == GrowthStage.SEEDLING) &&
            (peakHumidity >= 75 || peakRainProb >= 45 || peakDailyRainMm >= 1.5)
        ) {
            rawPoints += 6.0
        }
        if (recentSevereCount > 0 && (peakHumidity >= 70 || peakRainProb >= 35 || peakDailyRainMm >= 1.0)) {
            rawPoints += 5.0
        }
        if (openPlansCount > 0 && peakDailyRainMm >= 1.5) {
            rawPoints += 4.0
        }

        val normalizedScore = rawPoints.roundToInt().coerceIn(0, 100)
        val finalRisk = when {
            normalizedScore >= 70 -> WeatherRiskLevel.HIGH
            normalizedScore >= 40 -> WeatherRiskLevel.MODERATE
            else -> WeatherRiskLevel.LOW
        }
        val topRule = matchedRules.maxByOrNull { it.weight }
        return WeatherRiskAssessment(
            score = normalizedScore,
            riskLevel = finalRisk,
            spraySuitable = spraySuitable,
            matchedRuleIds = matchedRules.map { it.id },
            topNoteBn = topRule?.noteBn?.takeIf { it.isNotBlank() },
            topNoteEn = topRule?.noteEn?.takeIf { it.isNotBlank() }
        )
    }

    private fun matchesDayMetrics(
        rule: WeatherRiskRule,
        minTempC: Double,
        maxTempC: Double,
        humidityPct: Int,
        rainMm: Double,
        rainProbPct: Int
    ): Boolean {
        val tempOverlaps = (rule.minTempC == null || maxTempC >= rule.minTempC) &&
            (rule.maxTempC == null || minTempC <= rule.maxTempC)
        if (!tempOverlaps) return false

        val humOk = rule.minHumidityPct == null || humidityPct >= rule.minHumidityPct
        val rainOk = (rule.minRainMm == null || rainMm >= rule.minRainMm) ||
            (rule.minRainProbPct != null && rainProbPct >= rule.minRainProbPct)
        return humOk && rainOk
    }
}

