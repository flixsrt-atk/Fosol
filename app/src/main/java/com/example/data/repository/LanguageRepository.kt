package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

data class AppThemePreference(
    val colorSource: ColorSource = ColorSource.Botanical,
    val brightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM
)

class LanguageRepository(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")
    private val initialPermissionsPromptedKey = booleanPreferencesKey("initial_permissions_prompted_v1")
    private val themeColorSourceKey = stringPreferencesKey("theme_color_source_v2")
    private val legacyThemeModeKey = stringPreferencesKey("theme_color_mode_v1")
    private val legacyThemeCustomSeedKey = intPreferencesKey("theme_custom_seed_argb_v1")
    private val themeBrightnessKey = stringPreferencesKey("theme_brightness_mode_v1")

    val languageFlow: Flow<AppLanguage> = context.languageDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    val initialPermissionsPromptedFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[initialPermissionsPromptedKey] ?: false
    }

    val themePreferenceFlow: Flow<AppThemePreference> = context.languageDataStore.data.map { prefs ->
        val rawSource = prefs[themeColorSourceKey] ?: prefs[legacyThemeModeKey]
        val legacySeed = prefs[legacyThemeCustomSeedKey]
        AppThemePreference(
            colorSource = ColorSource.deserialize(rawSource, legacySeed),
            brightnessMode = ThemeBrightnessMode.fromWireName(prefs[themeBrightnessKey])
        )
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

    suspend fun setThemePreference(preference: AppThemePreference) {
        context.languageDataStore.edit { prefs ->
            prefs[themeColorSourceKey] = ColorSource.serialize(preference.colorSource)
            prefs[themeBrightnessKey] = preference.brightnessMode.wireName
            prefs.remove(legacyThemeModeKey)
            prefs.remove(legacyThemeCustomSeedKey)
        }
    }
}
