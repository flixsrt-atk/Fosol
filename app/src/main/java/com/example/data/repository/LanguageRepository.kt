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

enum class ThemeColorMode(val wireName: String) {
    SAGE_DEFAULT("sage_default"),
    SYSTEM_WALLPAPER("system_wallpaper"),
    CUSTOM_COLOR("custom_color");

    companion object {
        fun fromWireName(value: String?): ThemeColorMode =
            entries.firstOrNull { it.wireName == value } ?: SAGE_DEFAULT
    }
}

data class AppThemePreference(
    val mode: ThemeColorMode = ThemeColorMode.SAGE_DEFAULT,
    val customSeedArgb: Int? = null,
    val brightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM
)

class LanguageRepository(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")
    private val initialPermissionsPromptedKey = booleanPreferencesKey("initial_permissions_prompted_v1")
    private val themeModeKey = stringPreferencesKey("theme_color_mode_v1")
    private val themeCustomSeedKey = intPreferencesKey("theme_custom_seed_argb_v1")
    private val themeBrightnessKey = stringPreferencesKey("theme_brightness_mode_v1")

    val languageFlow: Flow<AppLanguage> = context.languageDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    val initialPermissionsPromptedFlow: Flow<Boolean> = context.languageDataStore.data.map { prefs ->
        prefs[initialPermissionsPromptedKey] ?: false
    }

    val themePreferenceFlow: Flow<AppThemePreference> = context.languageDataStore.data.map { prefs ->
        AppThemePreference(
            mode = ThemeColorMode.fromWireName(prefs[themeModeKey]),
            customSeedArgb = prefs[themeCustomSeedKey],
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
            prefs[themeModeKey] = preference.mode.wireName
            prefs[themeBrightnessKey] = preference.brightnessMode.wireName
            val seed = preference.customSeedArgb
            if (seed != null) {
                prefs[themeCustomSeedKey] = seed
            } else {
                prefs.remove(themeCustomSeedKey)
            }
        }
    }
}
