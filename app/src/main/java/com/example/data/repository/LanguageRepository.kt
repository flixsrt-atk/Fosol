package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.units.AreaUnit
import com.example.data.units.DoseDisplayMode
import com.example.data.units.LocalUnitSettings
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.languageDataStore by preferencesDataStore(name = "healthycropping_prefs")

enum class ThemeBrightnessMode(val wireName: String) {
    FOLLOW_SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromWireName(value: String?): ThemeBrightnessMode =
            entries.firstOrNull { it.wireName == value } ?: FOLLOW_SYSTEM
    }
}

enum class ThemePreset(
    val id: String,
    val seedArgb: Int
) {
    OCEAN("ocean", 0xFF1F6FB2.toInt()),
    AMBER("amber", 0xFFB26A00.toInt()),
    BERRY("berry", 0xFFB03A5B.toInt()),
    VIOLET("violet", 0xFF6A4FB8.toInt()),
    SLATE("slate", 0xFF4B5E6B.toInt())
}

sealed interface ColorSource {
    data object Botanical : ColorSource
    data class Preset(val preset: ThemePreset) : ColorSource
    data object SystemWallpaper : ColorSource
    data class Photo(val seedArgb: Int) : ColorSource

    companion object {
        fun serialize(source: ColorSource): String = when (source) {
            Botanical -> "botanical"
            is Preset -> "preset:${source.preset.id}"
            SystemWallpaper -> "wallpaper"
            is Photo -> "photo:${source.seedArgb}"
        }

        fun deserialize(wire: String?, legacySeedArgb: Int? = null): ColorSource {
            val trimmed = wire?.trim().orEmpty()
            return when {
                trimmed == "botanical" || trimmed == "sage_default" -> Botanical
                trimmed == "wallpaper" || trimmed == "system_wallpaper" -> SystemWallpaper
                trimmed.startsWith("preset:") -> {
                    val presetId = trimmed.removePrefix("preset:")
                    ThemePreset.entries.firstOrNull { it.id == presetId }?.let { Preset(it) } ?: Botanical
                }
                trimmed.startsWith("photo:") -> {
                    val argb = trimmed.removePrefix("photo:").toIntOrNull() ?: legacySeedArgb
                    if (argb != null) Photo(argb) else Botanical
                }
                trimmed == "custom_color" -> {
                    if (legacySeedArgb != null) Photo(legacySeedArgb) else Botanical
                }
                else -> Botanical
            }
        }
    }
}

enum class AppTextScale(
    val wireName: String,
    val multiplier: Float
) {
    NORMAL("normal", 1.0f),
    LARGE("large", 1.2f),
    EXTRA_LARGE("extra_large", 1.4f);

    companion object {
        fun fromWireName(value: String?): AppTextScale =
            entries.firstOrNull { it.wireName == value } ?: NORMAL
    }
}

data class AppThemePreference(
    val colorSource: ColorSource = ColorSource.Botanical,
    val brightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM,
    val textScale: AppTextScale = AppTextScale.NORMAL
)

class LanguageRepository(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")
    private val initialPermissionsPromptedKey = booleanPreferencesKey("initial_permissions_prompted_v1")
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed_v1")
    private val userDistrictUpazilaKey = stringPreferencesKey("user_district_upazila_v1")
    private val userPreferredCropsKey = stringSetPreferencesKey("user_preferred_crops_v1")
    private val cameraRationaleShownKey = booleanPreferencesKey("camera_rationale_shown_v1")
    private val notificationRationaleShownKey = booleanPreferencesKey("notification_rationale_shown_v1")
    private val themeColorSourceKey = stringPreferencesKey("theme_color_source_v2")
    private val legacyThemeModeKey = stringPreferencesKey("theme_color_mode_v1")
    private val legacyThemeCustomSeedKey = intPreferencesKey("theme_custom_seed_argb_v1")
    private val themeBrightnessKey = stringPreferencesKey("theme_brightness_mode_v1")
    private val appTextScaleKey = stringPreferencesKey("app_text_scale_v1")
    private val dailyScanDayKey = intPreferencesKey("daily_scan_day_v1")
    private val dailyScanCountKey = intPreferencesKey("daily_scan_count_v1")
    private val cachedWeatherJsonKey = stringPreferencesKey("cached_weather_json_v1")
    private val pendingAccountDeletionUidKey = stringPreferencesKey("pending_account_deletion_uid_v1")
    private val areaUnitKey = stringPreferencesKey("local_area_unit_v1")
    private val sqMetersPerBighaKey = doublePreferencesKey("sq_meters_per_bigha_v1")
    private val doseDisplayModeKey = stringPreferencesKey("dose_display_mode_v1")
    private val sprayerTankLitersKey = doublePreferencesKey("sprayer_tank_liters_v1")

    private fun mediaMigrationDoneKey(uid: String) = booleanPreferencesKey("media_migration_done_v1_$uid")
    private fun mediaMigrationCursorKey(uid: String) = stringPreferencesKey("media_migration_cursor_v1_$uid")

    val languageFlow: Flow<AppLanguage> = context.languageDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    val initialPermissionsPromptedFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[initialPermissionsPromptedKey] ?: false
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[onboardingCompletedKey] ?: false
    }

    val userDistrictUpazilaFlow: Flow<String> = context.languageDataStore.data.map { prefs ->
        prefs[userDistrictUpazilaKey].orEmpty()
    }

    val userPreferredCropsFlow: Flow<Set<String>> = context.languageDataStore.data.map { prefs ->
        prefs[userPreferredCropsKey].orEmpty()
    }

    val cameraRationaleShownFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[cameraRationaleShownKey] ?: false
    }

    val notificationRationaleShownFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[notificationRationaleShownKey] ?: false
    }

    fun checkedActionsForScanFlow(scanId: String): Flow<Set<Int>> {
        val key = stringSetPreferencesKey("scan_checked_steps_v1_$scanId")
        return context.languageDataStore.data.map { prefs ->
            prefs[key].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        }
    }

    val themePreferenceFlow: Flow<AppThemePreference> = context.languageDataStore.data.map { prefs ->
        val rawSource = prefs[themeColorSourceKey] ?: prefs[legacyThemeModeKey]
        val legacySeed = prefs[legacyThemeCustomSeedKey]
        AppThemePreference(
            colorSource = ColorSource.deserialize(rawSource, legacySeed),
            brightnessMode = ThemeBrightnessMode.fromWireName(prefs[themeBrightnessKey]),
            textScale = AppTextScale.fromWireName(prefs[appTextScaleKey])
        )
    }

    val dailyScanCountFlow: Flow<Int> = context.languageDataStore.data.map { prefs ->
        val today = currentCalendarDayKey()
        val storedDay = prefs[dailyScanDayKey]
        if (storedDay == today) (prefs[dailyScanCountKey] ?: 0).coerceAtLeast(0) else 0
    }

    val cachedWeatherJsonFlow: Flow<String?> = context.languageDataStore.data.map { prefs ->
        prefs[cachedWeatherJsonKey]
    }

    val localUnitSettingsFlow: Flow<LocalUnitSettings> = context.languageDataStore.data.map { prefs ->
        LocalUnitSettings(
            areaUnit = AreaUnit.fromWire(prefs[areaUnitKey]),
            sqMetersPerBigha = prefs[sqMetersPerBighaKey] ?: AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA,
            doseDisplayMode = DoseDisplayMode.fromWire(prefs[doseDisplayModeKey]),
            sprayerTankLiters = prefs[sprayerTankLitersKey] ?: 16.0
        ).sanitized()
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.languageDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun markInitialPermissionsPrompted() {
        context.languageDataStore.edit { prefs ->
            prefs[initialPermissionsPromptedKey] = true
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.languageDataStore.edit { prefs ->
            prefs[onboardingCompletedKey] = completed
        }
    }

    suspend fun saveUserPreferences(districtUpazila: String, cropWireNames: Set<String>) {
        context.languageDataStore.edit { prefs ->
            prefs[userDistrictUpazilaKey] = districtUpazila.trim().take(100)
            prefs[userPreferredCropsKey] = cropWireNames
        }
    }

    suspend fun markCameraRationaleShown() {
        context.languageDataStore.edit { prefs ->
            prefs[cameraRationaleShownKey] = true
        }
    }

    suspend fun markNotificationRationaleShown() {
        context.languageDataStore.edit { prefs ->
            prefs[notificationRationaleShownKey] = true
        }
    }

    suspend fun toggleActionStepDone(scanId: String, stepIndex: Int) {
        if (scanId.isBlank()) return
        val key = stringSetPreferencesKey("scan_checked_steps_v1_$scanId")
        val idxStr = stepIndex.toString()
        context.languageDataStore.edit { prefs ->
            val current = prefs[key].orEmpty().toMutableSet()
            if (!current.add(idxStr)) {
                current.remove(idxStr)
            }
            prefs[key] = current
        }
    }

    suspend fun setThemePreference(preference: AppThemePreference) {
        context.languageDataStore.edit { prefs ->
            prefs[themeColorSourceKey] = ColorSource.serialize(preference.colorSource)
            prefs[themeBrightnessKey] = preference.brightnessMode.wireName
            prefs[appTextScaleKey] = preference.textScale.wireName
            prefs.remove(legacyThemeModeKey)
            prefs.remove(legacyThemeCustomSeedKey)
        }
    }

    suspend fun incrementDailyScanCount(): Int {
        val today = currentCalendarDayKey()
        var updatedCount = 1
        context.languageDataStore.edit { prefs ->
            val current = if (prefs[dailyScanDayKey] == today) {
                (prefs[dailyScanCountKey] ?: 0).coerceAtLeast(0)
            } else {
                0
            }
            updatedCount = current + 1
            prefs[dailyScanDayKey] = today
            prefs[dailyScanCountKey] = updatedCount
        }
        return updatedCount
    }

    suspend fun saveCachedWeatherJson(json: String) {
        if (json.isBlank()) return
        context.languageDataStore.edit { prefs ->
            prefs[cachedWeatherJsonKey] = json
        }
    }

    suspend fun setLocalUnitSettings(settings: LocalUnitSettings) {
        val clean = settings.sanitized()
        context.languageDataStore.edit { prefs ->
            prefs[areaUnitKey] = clean.areaUnit.wireName
            prefs[sqMetersPerBighaKey] = clean.sqMetersPerBigha
            prefs[doseDisplayModeKey] = clean.doseDisplayMode.wireName
            prefs[sprayerTankLitersKey] = clean.sprayerTankLiters
        }
    }

    suspend fun isMediaMigrationDone(uid: String): Boolean {
        if (uid.isBlank()) return true
        return context.languageDataStore.data
            .map { prefs -> prefs[mediaMigrationDoneKey(uid)] ?: false }
            .firstOrNull() == true
    }

    suspend fun setMediaMigrationDone(uid: String, done: Boolean) {
        if (uid.isBlank()) return
        context.languageDataStore.edit { prefs ->
            prefs[mediaMigrationDoneKey(uid)] = done
            if (done) {
                prefs.remove(mediaMigrationCursorKey(uid))
            }
        }
    }

    suspend fun getMediaMigrationCursor(uid: String): String? {
        if (uid.isBlank()) return null
        return context.languageDataStore.data
            .map { prefs -> prefs[mediaMigrationCursorKey(uid)] }
            .firstOrNull()
    }

    suspend fun setMediaMigrationCursor(uid: String, cursorDocId: String) {
        if (uid.isBlank()) return
        context.languageDataStore.edit { prefs ->
            prefs[mediaMigrationCursorKey(uid)] = cursorDocId
        }
    }

    suspend fun setPendingAccountDeletionUid(uid: String?) {
        context.languageDataStore.edit { prefs ->
            if (uid.isNullOrBlank()) {
                prefs.remove(pendingAccountDeletionUidKey)
            } else {
                prefs[pendingAccountDeletionUidKey] = uid
            }
        }
    }

    suspend fun getPendingAccountDeletionUid(): String? =
        context.languageDataStore.data
            .map { prefs -> prefs[pendingAccountDeletionUidKey] }
            .firstOrNull()

    suspend fun clearUserDataKeepingLanguage() {
        context.languageDataStore.edit { prefs ->
            val keptLanguage = prefs[languageKey]
            prefs.clear()
            if (keptLanguage != null) {
                prefs[languageKey] = keptLanguage
            }
        }
    }

    private fun currentCalendarDayKey(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
}
