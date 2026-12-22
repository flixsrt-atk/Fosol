package com.example

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemePreset
import com.example.data.repository.isAutoDarkHour
import com.example.data.repository.languageDataStore
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.ThemeAndColourScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.StatusHealthyBg
import com.example.ui.theme.StatusHealthyFg
import com.example.ui.theme.StatusMildBg
import com.example.ui.theme.StatusMildFg
import com.example.ui.theme.StatusSevereBg
import com.example.ui.theme.StatusSevereFg
import com.example.ui.theme.resolveEffectiveThemePreference
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Task5ThemeAndColourTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `follow system migrates legacy preferences and persists across repository restarts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val brightnessKey = stringPreferencesKey("theme_brightness_mode_v1")
        val followKey = booleanPreferencesKey("theme_follow_system_v1")

        // Legacy FOLLOW_SYSTEM -> switch ON
        context.languageDataStore.edit { prefs ->
            prefs.remove(followKey)
            prefs[brightnessKey] = ThemeBrightnessMode.FOLLOW_SYSTEM.wireName
        }
        val migratedSystem = LanguageRepository(context).themePreferenceFlow.first()
        assertTrue(migratedSystem.followSystem)

        // Legacy LIGHT -> switch OFF + LIGHT
        context.languageDataStore.edit { prefs ->
            prefs.remove(followKey)
            prefs[brightnessKey] = ThemeBrightnessMode.LIGHT.wireName
        }
        val migratedLight = LanguageRepository(context).themePreferenceFlow.first()
        assertFalse(migratedLight.followSystem)
        assertEquals(ThemeBrightnessMode.LIGHT, migratedLight.brightnessMode)

        // Legacy DARK -> switch OFF + DARK
        context.languageDataStore.edit { prefs ->
            prefs.remove(followKey)
            prefs[brightnessKey] = ThemeBrightnessMode.DARK.wireName
        }
        val migratedDark = LanguageRepository(context).themePreferenceFlow.first()
        assertFalse(migratedDark.followSystem)
        assertEquals(ThemeBrightnessMode.DARK, migratedDark.brightnessMode)

        // Persist Follow system OFF + Berry swatch + Auto + Large text + More colors ON
        val writer = LanguageRepository(context)
        writer.setThemePreference(
            AppThemePreference(
                colorSource = ColorSource.Preset(ThemePreset.BERRY),
                brightnessMode = ThemeBrightnessMode.AUTO,
                textScale = AppTextScale.LARGE,
                followSystem = false,
                moreColorOptionsExpanded = true
            )
        )
        // Fresh repository instance simulates app restart
        val afterRestart = LanguageRepository(context).themePreferenceFlow.first()
        assertFalse(afterRestart.followSystem)
        assertEquals(ThemeBrightnessMode.AUTO, afterRestart.brightnessMode)
        assertEquals(ColorSource.Preset(ThemePreset.BERRY), afterRestart.colorSource)
        assertEquals(AppTextScale.LARGE, afterRestart.textScale)
        assertTrue(afterRestart.moreColorOptionsExpanded)

        // Toggle Follow system back ON + Custom hex seed
        val customSeed = 0xFF00A896.toInt()
        writer.setThemePreference(
            afterRestart.copy(
                followSystem = true,
                colorSource = ColorSource.Custom(customSeed)
            )
        )
        val afterSecondRestart = LanguageRepository(context).themePreferenceFlow.first()
        assertTrue(afterSecondRestart.followSystem)
        assertEquals(ColorSource.Custom(customSeed), afterSecondRestart.colorSource)

        // Reset shared Robolectric DataStore so other tests observe default state
        context.languageDataStore.edit { it.clear() }
        Unit
    }

    @Test
    fun `auto brightness schedule switches dark from 6pm to 6am`() {
        assertFalse(isAutoDarkHour(6))
        assertFalse(isAutoDarkHour(12))
        assertFalse(isAutoDarkHour(17))
        assertTrue(isAutoDarkHour(18))
        assertTrue(isAutoDarkHour(23))
        assertTrue(isAutoDarkHour(0))
        assertTrue(isAutoDarkHour(5))

        val savedAuto = AppThemePreference(
            colorSource = ColorSource.Preset(ThemePreset.OCEAN),
            brightnessMode = ThemeBrightnessMode.AUTO,
            followSystem = false
        )
        assertEquals(savedAuto, resolveEffectiveThemePreference(savedAuto, isLoginScreen = true))

        var dayBg = Color.Unspecified
        var nightBg = Color.Unspecified
        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = savedAuto,
                darkTheme = false,
                autoDarkProvider = { false }
            ) {
                val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
                SideEffect { dayBg = bg }
            }
            HealthyCroppingTheme(
                themePreference = savedAuto,
                darkTheme = false,
                autoDarkProvider = { true }
            ) {
                val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
                SideEffect { nightBg = bg }
            }
        }
        composeRule.waitForIdle()
        assertTrue(dayBg != nightBg)
    }

    @Test
    fun `theme and colour screen toggles follow system, more options, custom hex, and keeps status badges fixed`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        var pref by mutableStateOf(AppThemePreference())
        var healthyPair = Pair(Color.Unspecified, Color.Unspecified)
        var mildPair = Pair(Color.Unspecified, Color.Unspecified)
        var severePair = Pair(Color.Unspecified, Color.Unspecified)

        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = pref,
                darkTheme = false,
                autoDarkProvider = { false }
            ) {
                val h = statusHealthyColors()
                val m = statusMildColors()
                val s = statusSevereColors()
                SideEffect {
                    healthyPair = h.container to h.content
                    mildPair = m.container to m.content
                    severePair = s.container to s.content
                }
                ThemeAndColourScreen(
                    currentPreference = pref,
                    strings = en,
                    onSelectPreference = { pref = it },
                    onDismiss = {},
                    wallpaperSeedProvider = { null }
                )
            }
        }
        composeRule.waitForIdle()

        // Title matches English spec and Follow system starts ON (hides Light/Dark/Auto)
        composeRule.onNodeWithText("Theme & colour").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_follow_system_switch").assertIsOn()
        composeRule.onNodeWithTag("theme_brightness_light").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_brightness_dark").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_brightness_auto").assertDoesNotExist()

        // Turn Follow system OFF -> Light / Dark / Auto revealed
        composeRule.onNodeWithTag("theme_follow_system_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(pref.followSystem)
        composeRule.onNodeWithTag("theme_brightness_light").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_brightness_dark").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_brightness_auto").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_brightness_auto_hint").performScrollTo().assertIsDisplayed()

        // More colour options starts OFF -> extra swatches and custom picker hidden
        composeRule.onNodeWithTag("theme_swatch_red").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_custom_hex_input").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_pick_wallpaper_image").assertDoesNotExist()

        // Toggle More colour options ON -> reveals 6 extra swatches, custom picker, wallpaper, photo
        composeRule.onNodeWithTag("theme_more_colors_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(pref.moreColorOptionsExpanded)

        composeRule.onNodeWithTag("theme_swatch_red").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_green").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_teal").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_indigo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_pink").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_yellow").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_custom_hue_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_pick_wallpaper_image").performScrollTo().assertIsDisplayed()

        // Apply invalid hex -> error text displayed
        composeRule.onNodeWithTag("theme_custom_hex_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("theme_custom_hex_input").performTextInput("ZZZZ")
        composeRule.onNodeWithTag("theme_custom_hex_apply").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(en.themeCustomHexError).assertIsDisplayed()

        // Apply valid hex -> ColorSource.Custom applied immediately and status badges remain fixed
        composeRule.onNodeWithTag("theme_custom_hex_input").performTextClearance()
        composeRule.onNodeWithTag("theme_custom_hex_input").performTextInput("#1F6FB2")
        composeRule.onNodeWithTag("theme_custom_hex_apply").performClick()
        composeRule.waitForIdle()
        assertEquals(ColorSource.Custom(0xFF1F6FB2.toInt()), pref.colorSource)

        assertEquals(StatusHealthyBg to StatusHealthyFg, healthyPair)
        assertEquals(StatusMildBg to StatusMildFg, mildPair)
        assertEquals(StatusSevereBg to StatusSevereFg, severePair)
    }

    @Test
    fun `bangla theme and colour title renders cleanly`() {
        val bn = stringsFor(AppLanguage.BANGLA)
        composeRule.setContent {
            HealthyCroppingTheme(language = AppLanguage.BANGLA) {
                ThemeAndColourScreen(
                    currentPreference = AppThemePreference(),
                    strings = bn,
                    onSelectPreference = {},
                    onDismiss = {},
                    wallpaperSeedProvider = { null }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("থিম ও রঙ").assertIsDisplayed()
        composeRule.onNodeWithText(bn.themeFollowSystemTitle).assertIsDisplayed()
        composeRule.onNodeWithText(bn.themeMoreColorsTitle).performScrollTo().assertIsDisplayed()
    }
}
