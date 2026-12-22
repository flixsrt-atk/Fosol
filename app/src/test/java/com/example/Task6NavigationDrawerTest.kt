package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.AppNavigationDrawerSheet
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
class Task6NavigationDrawerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `drawer renders header order language toggle about sign out and debug last error`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        var aboutClicks = 0
        var signOutClicks = 0
        var lastErrorClicks = 0
        var deleteAccountClicks = 0

        composeRule.setContent {
            val strings = stringsFor(lang)
            HealthyCroppingTheme {
                AppNavigationDrawerSheet(
                    userName = "Karim Mia",
                    userEmail = "karim@example.com",
                    userPhotoUrl = null,
                    upcomingReminderCount = 2,
                    currentLanguage = lang,
                    strings = strings,
                    onSelectLanguage = { lang = it },
                    onOpenNearby = {},
                    onOpenReminderHub = {},
                    onOpenThemeAndColour = {},
                    onOpenLocalUnits = {},
                    onOpenTermsAndPrivacy = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTermsOfUse = {},
                    onOpenAccountDeletion = { deleteAccountClicks++ },
                    onOpenAbout = { aboutClicks++ },
                    onSignOutClick = { signOutClicks++ },
                    onOpenDebugLastError = { lastErrorClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("drawer_user_header").assertIsDisplayed()
        composeRule.onNodeWithText("Karim Mia").assertIsDisplayed()
        composeRule.onNodeWithText("karim@example.com").assertIsDisplayed()

        val orderedTags = buildList {
            add("drawer_user_header")
            add("menu_item_nearby")
            add("menu_item_reminders")
            add("menu_item_theme")
            add("drawer_language_row")
            add("menu_item_terms_and_privacy")
            add("menu_item_privacy_policy")
            add("menu_item_terms_of_use")
            add("menu_item_account_data")
            add("menu_item_about")
            add("sign_out_button")
            if (BuildConfig.DEBUG) add("menu_item_debug_last_error")
        }

        val topPositions = orderedTags.map { tag ->
            val nodeTop = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot().top
            val headerTop = composeRule.onNodeWithTag("drawer_user_header").getUnclippedBoundsInRoot().top
            tag to (nodeTop - headerTop)
        }
        for (i in 0 until topPositions.lastIndex) {
            val (prevTag, prevTop) = topPositions[i]
            val (nextTag, nextTop) = topPositions[i + 1]
            assertTrue(
                "Expected $prevTag ($prevTop) above $nextTag ($nextTop)",
                prevTop < nextTop
            )
        }

        composeRule.onNodeWithTag("lang_option_bn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.BANGLA, lang)

        composeRule.onNodeWithTag("menu_item_account_data").performScrollTo().performClick()
        assertEquals(1, deleteAccountClicks)

        composeRule.onNodeWithTag("menu_item_about").performScrollTo().performClick()
        assertEquals(1, aboutClicks)

        composeRule.onNodeWithTag("sign_out_button").performScrollTo().performClick()
        assertEquals(1, signOutClicks)

        if (BuildConfig.DEBUG) {
            composeRule.onNodeWithTag("menu_item_debug_last_error").performScrollTo().performClick()
            assertEquals(1, lastErrorClicks)
        }
    }
}
