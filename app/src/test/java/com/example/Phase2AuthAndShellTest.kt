package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.auth.AuthScreen
import com.example.ui.components.AppNavigationDrawerSheet
import com.example.ui.components.ThemePickerDialog
import com.example.ui.theme.HealthyCroppingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2AuthAndShellTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `auth screen phone portrait enforces 48dp targets and live language toggle`() {
        var language by mutableStateOf(AppLanguage.BANGLA)

        composeRule.setContent {
            val strings = stringsFor(language)
            HealthyCroppingTheme {
                AuthScreen(
                    language = language,
                    strings = strings,
                    onLanguageChange = { language = it },
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_features_card").assertIsDisplayed()
        composeRule.onNodeWithTag("lang_option_bn").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("lang_option_en").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(58.dp)

        composeRule.onNodeWithText(stringsFor(AppLanguage.BANGLA).authHeadline).assertIsDisplayed()
        composeRule.onNodeWithTag("lang_option_en").performClick()
        composeRule.waitForIdle()

        assertEquals(AppLanguage.ENGLISH, language)
        composeRule.onNodeWithText(stringsFor(AppLanguage.ENGLISH).authHeadline).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp-320dpi")
    fun `auth screen expanded tablet uses two pane layout in bangla extra large`() {
        val strings = stringsFor(AppLanguage.BANGLA)
        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.LIGHT,
                    textScale = AppTextScale.EXTRA_LARGE
                )
            ) {
                AuthScreen(
                    language = AppLanguage.BANGLA,
                    strings = strings,
                    onLanguageChange = {},
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_tablet_two_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_features_card").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun `top bar actions meet 48dp bounds and drawer invokes actions cleanly`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var pref by mutableStateOf(AppThemePreference())
        var openedTheme = false
        var openedNearby = false
        var openedReminders = false
        var synced = false

        composeRule.setContent {
            HealthyCroppingTheme(themePreference = pref) {
                androidx.compose.foundation.layout.Column {
                    MainTopBarActions(
                        isOnline = true,
                        pendingCount = 2,
                        isSyncingPending = false,
                        upcomingReminderCount = 1,
                        strings = strings,
                        compactStatus = true,
                        onSyncClick = { synced = true },
                        onOpenReminderHub = { openedReminders = true }
                    )
                    AppNavigationDrawerSheet(
                        userName = "Rahim Uddin",
                        userEmail = "rahim@example.com",
                        userPhotoUrl = null,
                        upcomingReminderCount = 1,
                        currentLanguage = AppLanguage.ENGLISH,
                        strings = strings,
                        onSelectLanguage = {},
                        onOpenNearby = { openedNearby = true },
                        onOpenReminderHub = { openedReminders = true },
                        onOpenThemeAndColour = { openedTheme = true },
                        onOpenLocalUnits = {},
                        onOpenTermsAndPrivacy = {},
                        onOpenPrivacyPolicy = {},
                        onOpenTermsOfUse = {},
                        onOpenAccountDeletion = {},
                        onOpenAbout = {},
                        onSignOutClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("top_bar_more_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_sync_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(synced)

        composeRule.onNodeWithTag("top_bar_reminders_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(openedReminders)

        openedReminders = false
        composeRule.onNodeWithTag("menu_item_nearby").performScrollTo().performClick()
        assertTrue(openedNearby)

        composeRule.onNodeWithTag("menu_item_reminders").performScrollTo().performClick()
        assertTrue(openedReminders)

        composeRule.onNodeWithTag("menu_item_theme").performScrollTo().performClick()
        assertTrue(openedTheme)

        composeRule.onNodeWithTag("sign_out_button").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `theme picker selects swatches cleanly and enforces 48dp done button`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var pref by mutableStateOf(AppThemePreference())

        composeRule.setContent {
            HealthyCroppingTheme(themePreference = pref) {
                ThemePickerDialog(
                    currentPreference = pref,
                    strings = strings,
                    onSelectPreference = { pref = it },
                    onDismiss = {},
                    wallpaperSeedProvider = { null }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_swatch_botanical").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("theme_brightness_dark").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_follow_system_switch").performClick()
        composeRule.waitForIdle()
        assertEquals(false, pref.followSystem)
        composeRule.onNodeWithTag("theme_brightness_dark").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(ThemeBrightnessMode.DARK, pref.brightnessMode)
        composeRule.onNodeWithTag("theme_dialog_done_button").assertHeightIsAtLeast(48.dp)
    }
}
