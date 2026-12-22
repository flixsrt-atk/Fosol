package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.ConfigUpdateListenerRegistration
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray

data class RemoteConfigSnapshot(
    val aiUseTemplates: Boolean = RemoteConfigRepository.DEFAULT_AI_USE_TEMPLATES,
    val aiTemplateDiagnosis: String = RemoteConfigRepository.DEFAULT_TEMPLATE_DIAGNOSIS,
    val aiTemplateComparison: String = RemoteConfigRepository.DEFAULT_TEMPLATE_COMPARISON,
    val aiTemplateFollowup: String = RemoteConfigRepository.DEFAULT_TEMPLATE_FOLLOWUP,
    val aiTemplateTranslation: String = RemoteConfigRepository.DEFAULT_TEMPLATE_TRANSLATION,
    val aiPrimaryModel: String = RemoteConfigRepository.DEFAULT_PRIMARY_MODEL,
    val aiFallbackModel: String = RemoteConfigRepository.DEFAULT_FALLBACK_MODEL,
    val trustHighMin: Int = RemoteConfigRepository.DEFAULT_TRUST_HIGH_MIN,
    val trustMediumMin: Int = RemoteConfigRepository.DEFAULT_TRUST_MEDIUM_MIN,
    val trustCandidateGapMin: Int = RemoteConfigRepository.DEFAULT_TRUST_CANDIDATE_GAP_MIN,
    val blurMin: Double = RemoteConfigRepository.DEFAULT_BLUR_MIN,
    val dailyScanSoftCap: Int = RemoteConfigRepository.DEFAULT_DAILY_SCAN_SOFT_CAP,
    val tileUrlTemplate: String = RemoteConfigRepository.DEFAULT_TILE_URL_TEMPLATE,
    val overpassEndpoints: List<String> = RemoteConfigRepository.DEFAULT_OVERPASS_ENDPOINTS,
    val weatherAlertsEnabled: Boolean = RemoteConfigRepository.DEFAULT_WEATHER_ALERTS_ENABLED,
    val qualityLaplacianMin: Double = RemoteConfigRepository.DEFAULT_QUALITY_LAPLACIAN_MIN,
    val qualityMeanLumaMin: Double = RemoteConfigRepository.DEFAULT_QUALITY_MEAN_LUMA_MIN,
    val qualityMeanLumaMax: Double = RemoteConfigRepository.DEFAULT_QUALITY_MEAN_LUMA_MAX,
    val qualityDarkShareMax: Double = RemoteConfigRepository.DEFAULT_QUALITY_DARK_SHARE_MAX,
    val qualityBrightShareMax: Double = RemoteConfigRepository.DEFAULT_QUALITY_BRIGHT_SHARE_MAX,
    val qualityPlantMin: Double = RemoteConfigRepository.DEFAULT_QUALITY_PLANT_MIN,
    val qualityNotPlantMax: Double = RemoteConfigRepository.DEFAULT_QUALITY_NOT_PLANT_MAX,
    val newUiEnabled: Boolean = RemoteConfigRepository.DEFAULT_NEW_UI_ENABLED,
    val aiImagePreviewEnabled: Boolean = RemoteConfigRepository.DEFAULT_AI_IMAGE_PREVIEW_ENABLED
) {
    fun toImageQualityConfig(): com.example.data.offline.ImageQualityConfig =
        com.example.data.offline.ImageQualityConfig(
            blurMin = qualityLaplacianMin,
            meanLumaMin = qualityMeanLumaMin,
            meanLumaMax = qualityMeanLumaMax,
            darkPixelShareMax = qualityDarkShareMax,
            brightPixelShareMax = qualityBrightShareMax,
            plantMin = qualityPlantMin,
            notPlantMax = qualityNotPlantMax
        )
}

interface RemoteConfigSource {
    suspend fun configureAndFetch(defaults: Map<String, Any>): Map<String, Any>?
    fun readValues(): Map<String, Any>?
    fun registerRealtimeUpdates(onActivated: (Map<String, Any>) -> Unit): AutoCloseable? = null
}

private class FirebaseRemoteConfigSource : RemoteConfigSource {
    private fun instanceOrNull(): FirebaseRemoteConfig? = runCatching { Firebase.remoteConfig }.getOrNull()

    override suspend fun configureAndFetch(defaults: Map<String, Any>): Map<String, Any>? {
        val rc = instanceOrNull() ?: return null
        val minIntervalSec = if (BuildConfig.DEBUG) 3600L else 43_200L
        runCatching {
            rc.setConfigSettingsAsync(
                remoteConfigSettings {
                    minimumFetchIntervalInSeconds = minIntervalSec
                }
            ).await()
            rc.setDefaultsAsync(defaults).await()
            rc.fetchAndActivate().await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Remote Config fetchAndActivate failed; using cached/default values", e)
        }
        return extractMap(rc)
    }

    override fun readValues(): Map<String, Any>? {
        val rc = instanceOrNull() ?: return null
        return extractMap(rc)
    }

    override fun registerRealtimeUpdates(onActivated: (Map<String, Any>) -> Unit): AutoCloseable? {
        val rc = instanceOrNull() ?: return null
        val reg: ConfigUpdateListenerRegistration = runCatching {
            rc.addOnConfigUpdateListener(object : ConfigUpdateListener {
                override fun onUpdate(configUpdate: ConfigUpdate) {
                    rc.activate().addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            onActivated(extractMap(rc))
                        }
                    }
                }

                override fun onError(error: FirebaseRemoteConfigException) {
                    Log.w(TAG, "Remote Config realtime update error: ${error.code}", error)
                }
            })
        }.getOrNull() ?: return null
        return AutoCloseable { runCatching { reg.remove() } }
    }

    private fun extractMap(rc: FirebaseRemoteConfig): Map<String, Any> = mapOf(
        RemoteConfigRepository.KEY_AI_USE_TEMPLATES to rc.getBoolean(RemoteConfigRepository.KEY_AI_USE_TEMPLATES),
        RemoteConfigRepository.KEY_AI_TEMPLATE_DIAGNOSIS to rc.getString(RemoteConfigRepository.KEY_AI_TEMPLATE_DIAGNOSIS),
        RemoteConfigRepository.KEY_AI_TEMPLATE_COMPARISON to rc.getString(RemoteConfigRepository.KEY_AI_TEMPLATE_COMPARISON),
        RemoteConfigRepository.KEY_AI_TEMPLATE_FOLLOWUP to rc.getString(RemoteConfigRepository.KEY_AI_TEMPLATE_FOLLOWUP),
        RemoteConfigRepository.KEY_AI_TEMPLATE_TRANSLATION to rc.getString(RemoteConfigRepository.KEY_AI_TEMPLATE_TRANSLATION),
        RemoteConfigRepository.KEY_AI_PRIMARY_MODEL to rc.getString(RemoteConfigRepository.KEY_AI_PRIMARY_MODEL),
        RemoteConfigRepository.KEY_AI_FALLBACK_MODEL to rc.getString(RemoteConfigRepository.KEY_AI_FALLBACK_MODEL),
        RemoteConfigRepository.KEY_TRUST_HIGH_MIN to rc.getLong(RemoteConfigRepository.KEY_TRUST_HIGH_MIN),
        RemoteConfigRepository.KEY_TRUST_MEDIUM_MIN to rc.getLong(RemoteConfigRepository.KEY_TRUST_MEDIUM_MIN),
        RemoteConfigRepository.KEY_TRUST_CANDIDATE_GAP_MIN to rc.getLong(RemoteConfigRepository.KEY_TRUST_CANDIDATE_GAP_MIN),
        RemoteConfigRepository.KEY_BLUR_MIN to rc.getDouble(RemoteConfigRepository.KEY_BLUR_MIN),
        RemoteConfigRepository.KEY_DAILY_SCAN_SOFT_CAP to rc.getLong(RemoteConfigRepository.KEY_DAILY_SCAN_SOFT_CAP),
        RemoteConfigRepository.KEY_TILE_URL_TEMPLATE to rc.getString(RemoteConfigRepository.KEY_TILE_URL_TEMPLATE),
        RemoteConfigRepository.KEY_OVERPASS_ENDPOINTS to rc.getString(RemoteConfigRepository.KEY_OVERPASS_ENDPOINTS),
        RemoteConfigRepository.KEY_WEATHER_ALERTS_ENABLED to rc.getBoolean(RemoteConfigRepository.KEY_WEATHER_ALERTS_ENABLED),
        RemoteConfigRepository.KEY_QUALITY_LAPLACIAN_MIN to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_LAPLACIAN_MIN),
        RemoteConfigRepository.KEY_QUALITY_MEAN_LUMA_MIN to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_MEAN_LUMA_MIN),
        RemoteConfigRepository.KEY_QUALITY_MEAN_LUMA_MAX to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_MEAN_LUMA_MAX),
        RemoteConfigRepository.KEY_QUALITY_DARK_SHARE_MAX to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_DARK_SHARE_MAX),
        RemoteConfigRepository.KEY_QUALITY_BRIGHT_SHARE_MAX to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_BRIGHT_SHARE_MAX),
        RemoteConfigRepository.KEY_QUALITY_PLANT_MIN to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_PLANT_MIN),
        RemoteConfigRepository.KEY_QUALITY_NOT_PLANT_MAX to rc.getDouble(RemoteConfigRepository.KEY_QUALITY_NOT_PLANT_MAX),
        RemoteConfigRepository.KEY_NEW_UI_ENABLED to rc.getBoolean(RemoteConfigRepository.KEY_NEW_UI_ENABLED),
        RemoteConfigRepository.KEY_AI_IMAGE_PREVIEW_ENABLED to rc.getBoolean(RemoteConfigRepository.KEY_AI_IMAGE_PREVIEW_ENABLED)
    )

    companion object {
        private const val TAG = "RemoteConfigSource"
    }
}

class RemoteConfigRepository(
    private val source: RemoteConfigSource = FirebaseRemoteConfigSource()
) {
    private val _snapshot = MutableStateFlow(RemoteConfigSnapshot())
    val snapshot: StateFlow<RemoteConfigSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var realtimeRegistration: AutoCloseable? = null

    fun current(): RemoteConfigSnapshot = _snapshot.value

    suspend fun fetchAndActivateNonBlocking(): RemoteConfigSnapshot {
        val values = try {
            source.configureAndFetch(inAppDefaults())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config fetch failed", e)
            source.readValues()
        }
        val parsed = parseSnapshot(values)
        _snapshot.value = parsed
        return parsed
    }

    fun refreshFromActivated() {
        val values = runCatching { source.readValues() }.getOrNull() ?: return
        _snapshot.value = parseSnapshot(values)
    }

    fun startRealtimeUpdates() {
        if (realtimeRegistration != null) return
        realtimeRegistration = runCatching {
            source.registerRealtimeUpdates { updated ->
                _snapshot.value = parseSnapshot(updated)
            }
        }.getOrNull()
    }

    fun stopRealtimeUpdates() {
        runCatching { realtimeRegistration?.close() }
        realtimeRegistration = null
    }

    companion object {
        private const val TAG = "RemoteConfigRepository"

        const val KEY_AI_USE_TEMPLATES = "ai_use_templates"
        const val KEY_AI_TEMPLATE_DIAGNOSIS = "ai_template_diagnosis"
        const val KEY_AI_TEMPLATE_COMPARISON = "ai_template_comparison"
        const val KEY_AI_TEMPLATE_FOLLOWUP = "ai_template_followup"
        const val KEY_AI_TEMPLATE_TRANSLATION = "ai_template_translation"
        const val KEY_AI_PRIMARY_MODEL = "ai_primary_model"
        const val KEY_AI_FALLBACK_MODEL = "ai_fallback_model"
        const val KEY_TRUST_HIGH_MIN = "trust_high_min"
        const val KEY_TRUST_MEDIUM_MIN = "trust_medium_min"
        const val KEY_TRUST_CANDIDATE_GAP_MIN = "trust_candidate_gap_min"
        const val KEY_BLUR_MIN = "blur_min"
        const val KEY_DAILY_SCAN_SOFT_CAP = "daily_scan_soft_cap"
        const val KEY_TILE_URL_TEMPLATE = "tile_url_template"
        const val KEY_OVERPASS_ENDPOINTS = "overpass_endpoints"
        const val KEY_WEATHER_ALERTS_ENABLED = "weather_alerts_enabled"
        const val KEY_QUALITY_LAPLACIAN_MIN = "quality_laplacian_min"
        const val KEY_QUALITY_MEAN_LUMA_MIN = "quality_mean_luma_min"
        const val KEY_QUALITY_MEAN_LUMA_MAX = "quality_mean_luma_max"
        const val KEY_QUALITY_DARK_SHARE_MAX = "quality_dark_share_max"
        const val KEY_QUALITY_BRIGHT_SHARE_MAX = "quality_bright_share_max"
        const val KEY_QUALITY_PLANT_MIN = "quality_plant_min"
        const val KEY_QUALITY_NOT_PLANT_MAX = "quality_not_plant_max"
        const val KEY_NEW_UI_ENABLED = "new_ui_enabled"
        const val KEY_AI_IMAGE_PREVIEW_ENABLED = "ai_image_preview_enabled"

        const val DEFAULT_AI_USE_TEMPLATES = false
        const val DEFAULT_TEMPLATE_DIAGNOSIS = "crop_diagnosis_v2"
        const val DEFAULT_TEMPLATE_COMPARISON = "before_after_comparison_v2"
        const val DEFAULT_TEMPLATE_FOLLOWUP = "agronomist_followup_v2"
        const val DEFAULT_TEMPLATE_TRANSLATION = "scan_translation_v2"
        const val DEFAULT_PRIMARY_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_TRUST_HIGH_MIN = 80
        const val DEFAULT_TRUST_MEDIUM_MIN = 60
        const val DEFAULT_TRUST_CANDIDATE_GAP_MIN = 15
        const val DEFAULT_BLUR_MIN = 0.25
        const val DEFAULT_DAILY_SCAN_SOFT_CAP = 20
        const val DEFAULT_TILE_URL_TEMPLATE = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        const val DEFAULT_OVERPASS_ENDPOINTS_JSON =
            "[\"https://overpass-api.de/api/interpreter\",\"https://overpass.kumi.systems/api/interpreter\",\"https://overpass.private.coffee/api/interpreter\"]"
        val DEFAULT_OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"
        )
        const val DEFAULT_WEATHER_ALERTS_ENABLED = true
        const val DEFAULT_NEW_UI_ENABLED = true
        const val DEFAULT_AI_IMAGE_PREVIEW_ENABLED = false
        const val DEFAULT_QUALITY_LAPLACIAN_MIN = 120.0
        const val DEFAULT_QUALITY_MEAN_LUMA_MIN = 42.0
        const val DEFAULT_QUALITY_MEAN_LUMA_MAX = 218.0
        const val DEFAULT_QUALITY_DARK_SHARE_MAX = 0.45
        const val DEFAULT_QUALITY_BRIGHT_SHARE_MAX = 0.45
        const val DEFAULT_QUALITY_PLANT_MIN = 0.12
        const val DEFAULT_QUALITY_NOT_PLANT_MAX = 0.03

        @Volatile
        private var sharedInstance: RemoteConfigRepository? = null

        fun shared(): RemoteConfigRepository {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: RemoteConfigRepository().also { sharedInstance = it }
            }
        }

        fun inAppDefaults(): Map<String, Any> = mapOf(
            KEY_AI_USE_TEMPLATES to DEFAULT_AI_USE_TEMPLATES,
            KEY_AI_TEMPLATE_DIAGNOSIS to DEFAULT_TEMPLATE_DIAGNOSIS,
            KEY_AI_TEMPLATE_COMPARISON to DEFAULT_TEMPLATE_COMPARISON,
            KEY_AI_TEMPLATE_FOLLOWUP to DEFAULT_TEMPLATE_FOLLOWUP,
            KEY_AI_TEMPLATE_TRANSLATION to DEFAULT_TEMPLATE_TRANSLATION,
            KEY_AI_PRIMARY_MODEL to DEFAULT_PRIMARY_MODEL,
            KEY_AI_FALLBACK_MODEL to DEFAULT_FALLBACK_MODEL,
            KEY_TRUST_HIGH_MIN to DEFAULT_TRUST_HIGH_MIN.toLong(),
            KEY_TRUST_MEDIUM_MIN to DEFAULT_TRUST_MEDIUM_MIN.toLong(),
            KEY_TRUST_CANDIDATE_GAP_MIN to DEFAULT_TRUST_CANDIDATE_GAP_MIN.toLong(),
            KEY_BLUR_MIN to DEFAULT_BLUR_MIN,
            KEY_DAILY_SCAN_SOFT_CAP to DEFAULT_DAILY_SCAN_SOFT_CAP.toLong(),
            KEY_TILE_URL_TEMPLATE to DEFAULT_TILE_URL_TEMPLATE,
            KEY_OVERPASS_ENDPOINTS to DEFAULT_OVERPASS_ENDPOINTS_JSON,
            KEY_WEATHER_ALERTS_ENABLED to DEFAULT_WEATHER_ALERTS_ENABLED,
            KEY_QUALITY_LAPLACIAN_MIN to DEFAULT_QUALITY_LAPLACIAN_MIN,
            KEY_QUALITY_MEAN_LUMA_MIN to DEFAULT_QUALITY_MEAN_LUMA_MIN,
            KEY_QUALITY_MEAN_LUMA_MAX to DEFAULT_QUALITY_MEAN_LUMA_MAX,
            KEY_QUALITY_DARK_SHARE_MAX to DEFAULT_QUALITY_DARK_SHARE_MAX,
            KEY_QUALITY_BRIGHT_SHARE_MAX to DEFAULT_QUALITY_BRIGHT_SHARE_MAX,
            KEY_QUALITY_PLANT_MIN to DEFAULT_QUALITY_PLANT_MIN,
            KEY_QUALITY_NOT_PLANT_MAX to DEFAULT_QUALITY_NOT_PLANT_MAX,
            KEY_NEW_UI_ENABLED to DEFAULT_NEW_UI_ENABLED,
            KEY_AI_IMAGE_PREVIEW_ENABLED to DEFAULT_AI_IMAGE_PREVIEW_ENABLED
        )

        internal fun parseSnapshot(values: Map<String, Any>?): RemoteConfigSnapshot {
            if (values == null) return RemoteConfigSnapshot()

            val trustMedium = values.intOrDefault(KEY_TRUST_MEDIUM_MIN, DEFAULT_TRUST_MEDIUM_MIN).coerceIn(10, 90)
            val trustHigh = values.intOrDefault(KEY_TRUST_HIGH_MIN, DEFAULT_TRUST_HIGH_MIN)
                .coerceIn(trustMedium + 5, 99)

            val rawTileTemplate = values.nonBlankString(KEY_TILE_URL_TEMPLATE, DEFAULT_TILE_URL_TEMPLATE)
            val validTileTemplate = if (
                rawTileTemplate.startsWith("https://") &&
                rawTileTemplate.contains("{z}") &&
                rawTileTemplate.contains("{x}") &&
                rawTileTemplate.contains("{y}")
            ) {
                rawTileTemplate
            } else {
                DEFAULT_TILE_URL_TEMPLATE
            }

            return RemoteConfigSnapshot(
                aiUseTemplates = values.booleanOrDefault(KEY_AI_USE_TEMPLATES, DEFAULT_AI_USE_TEMPLATES),
                aiTemplateDiagnosis = values.nonBlankString(KEY_AI_TEMPLATE_DIAGNOSIS, DEFAULT_TEMPLATE_DIAGNOSIS),
                aiTemplateComparison = values.nonBlankString(KEY_AI_TEMPLATE_COMPARISON, DEFAULT_TEMPLATE_COMPARISON),
                aiTemplateFollowup = values.nonBlankString(KEY_AI_TEMPLATE_FOLLOWUP, DEFAULT_TEMPLATE_FOLLOWUP),
                aiTemplateTranslation = values.nonBlankString(KEY_AI_TEMPLATE_TRANSLATION, DEFAULT_TEMPLATE_TRANSLATION),
                aiPrimaryModel = values.nonBlankString(KEY_AI_PRIMARY_MODEL, DEFAULT_PRIMARY_MODEL),
                aiFallbackModel = values.nonBlankString(KEY_AI_FALLBACK_MODEL, DEFAULT_FALLBACK_MODEL),
                trustHighMin = trustHigh,
                trustMediumMin = trustMedium,
                trustCandidateGapMin = values.intOrDefault(
                    KEY_TRUST_CANDIDATE_GAP_MIN,
                    DEFAULT_TRUST_CANDIDATE_GAP_MIN
                ).coerceIn(5, 50),
                blurMin = values.doubleOrDefault(KEY_BLUR_MIN, DEFAULT_BLUR_MIN).coerceIn(0.05, 0.95),
                dailyScanSoftCap = values.intOrDefault(
                    KEY_DAILY_SCAN_SOFT_CAP,
                    DEFAULT_DAILY_SCAN_SOFT_CAP
                ).coerceIn(5, 200),
                tileUrlTemplate = validTileTemplate,
                overpassEndpoints = parseOverpassEndpoints(values[KEY_OVERPASS_ENDPOINTS] as? String),
                weatherAlertsEnabled = values.booleanOrDefault(
                    KEY_WEATHER_ALERTS_ENABLED,
                    DEFAULT_WEATHER_ALERTS_ENABLED
                ),
                qualityLaplacianMin = values.doubleOrDefault(
                    KEY_QUALITY_LAPLACIAN_MIN,
                    DEFAULT_QUALITY_LAPLACIAN_MIN
                ).coerceIn(10.0, 2000.0),
                qualityMeanLumaMin = values.doubleOrDefault(
                    KEY_QUALITY_MEAN_LUMA_MIN,
                    DEFAULT_QUALITY_MEAN_LUMA_MIN
                ).coerceIn(5.0, 120.0),
                qualityMeanLumaMax = values.doubleOrDefault(
                    KEY_QUALITY_MEAN_LUMA_MAX,
                    DEFAULT_QUALITY_MEAN_LUMA_MAX
                ).coerceIn(150.0, 250.0),
                qualityDarkShareMax = values.doubleOrDefault(
                    KEY_QUALITY_DARK_SHARE_MAX,
                    DEFAULT_QUALITY_DARK_SHARE_MAX
                ).coerceIn(0.10, 0.95),
                qualityBrightShareMax = values.doubleOrDefault(
                    KEY_QUALITY_BRIGHT_SHARE_MAX,
                    DEFAULT_QUALITY_BRIGHT_SHARE_MAX
                ).coerceIn(0.10, 0.95),
                qualityPlantMin = values.doubleOrDefault(
                    KEY_QUALITY_PLANT_MIN,
                    DEFAULT_QUALITY_PLANT_MIN
                ).coerceIn(0.02, 0.80),
                qualityNotPlantMax = values.doubleOrDefault(
                    KEY_QUALITY_NOT_PLANT_MAX,
                    DEFAULT_QUALITY_NOT_PLANT_MAX
                ).coerceIn(0.0, 0.30),
                newUiEnabled = values.booleanOrDefault(
                    KEY_NEW_UI_ENABLED,
                    DEFAULT_NEW_UI_ENABLED
                ),
                aiImagePreviewEnabled = values.booleanOrDefault(
                    KEY_AI_IMAGE_PREVIEW_ENABLED,
                    DEFAULT_AI_IMAGE_PREVIEW_ENABLED
                )
            )
        }

        internal fun parseOverpassEndpoints(rawJson: String?): List<String> {
            val trimmed = rawJson?.trim().orEmpty()
            if (trimmed.isEmpty()) return DEFAULT_OVERPASS_ENDPOINTS
            val parsed = runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val url = arr.optString(i, "").trim()
                        if (url.startsWith("https://")) {
                            add(url)
                        }
                    }
                }
            }.getOrDefault(emptyList())
            return parsed.ifEmpty { DEFAULT_OVERPASS_ENDPOINTS }
        }

        private fun Map<String, Any>.booleanOrDefault(key: String, default: Boolean): Boolean =
            when (val v = this[key]) {
                is Boolean -> v
                is String -> v.toBooleanStrictOrNull() ?: default
                else -> default
            }

        private fun Map<String, Any>.intOrDefault(key: String, default: Int): Int =
            when (val v = this[key]) {
                is Int -> v
                is Long -> v.toInt()
                is Double -> v.toInt()
                is String -> v.trim().toIntOrNull() ?: default
                else -> default
            }

        private fun Map<String, Any>.doubleOrDefault(key: String, default: Double): Double =
            when (val v = this[key]) {
                is Double -> v
                is Float -> v.toDouble()
                is Long -> v.toDouble()
                is Int -> v.toDouble()
                is String -> v.trim().toDoubleOrNull() ?: default
                else -> default
            }

        private fun Map<String, Any>.nonBlankString(key: String, default: String): String =
            (this[key] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: default
    }
}
