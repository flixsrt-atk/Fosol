package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.HistoryScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2HistoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleScans(): List<ScanRecord> = listOf(
        ScanRecord(
            id = "h1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            healthStatus = HealthStatus.MILD.wireName,
            summary = "Small spots on leaf"
        ),
        ScanRecord(
            id = "h2",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "Potato",
            diseaseName = "Healthy Potato Leaf",
            healthStatus = HealthStatus.HEALTHY.wireName,
            summary = "No active spots"
        )
    )

    @Test
    fun `search and filter update visible scans and empty filter shows reset CTA`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val scans = sampleScans()

        composeRule.setContent {
            HealthyCroppingTheme {
                HistoryScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    scansState = UiState.Success(scans),
                    selectedScan = null,
                    followUpState = FollowUpUiState.Idle,
                    onSelectScan = {},
                    onDeleteScan = {},
                    onAskFollowUp = { _, _ -> },
                    onStartScan = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_count_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_card_h1").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_card_h2").assertIsDisplayed()

        // Filter to SEVERE -> shows calm empty-filter card with Show All reset button
        composeRule.onNodeWithTag("history_filter_severe").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_filter_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("history_empty_card").assertDoesNotExist()
        composeRule.onNodeWithTag("history_clear_filters_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_card_h1").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_card_h2").assertIsDisplayed()

        // Search filters down to matching crop/disease
        composeRule.onNodeWithTag("history_search_input").performTextInput("Potato")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_card_h1").assertDoesNotExist()
        composeRule.onNodeWithTag("scan_card_h2").assertIsDisplayed()
    }

    @Test
    fun `empty history renders calm onboarding CTA and reminder hub button in Bangla dark 1_4x`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        var startedScan = false
        var openedHub = false

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.4f)
            ) {
                HealthyCroppingTheme(
                    themePreference = AppThemePreference(
                        colorSource = ColorSource.Botanical,
                        brightnessMode = ThemeBrightnessMode.DARK,
                        textScale = AppTextScale.NORMAL
                    )
                ) {
                    HistoryScreen(
                        strings = bnStrings,
                        language = AppLanguage.BANGLA,
                        isOnline = true,
                        scansState = UiState.Success(emptyList()),
                        selectedScan = null,
                        followUpState = FollowUpUiState.Idle,
                        onSelectScan = {},
                        onDeleteScan = {},
                        onAskFollowUp = { _, _ -> },
                        onStartScan = { startedScan = true },
                        onOpenReminderHub = { openedHub = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("history_open_reminder_hub_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("history_start_scan_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(openedHub)
        assertTrue(startedScan)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h720dp-320dpi")
    fun `expanded tablet displays side by side list detail pane`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val scans = sampleScans()
        var selected by mutableStateOf<ScanRecord?>(null)

        composeRule.setContent {
            HealthyCroppingTheme {
                HistoryScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    scansState = UiState.Success(scans),
                    selectedScan = selected,
                    followUpState = FollowUpUiState.Idle,
                    onSelectScan = { selected = it },
                    onDeleteScan = {},
                    onAskFollowUp = { _, _ -> },
                    onStartScan = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_detail_pane").assertIsDisplayed()
        composeRule.onNodeWithText(strings.historySelectPromptTitle).assertIsDisplayed()

        composeRule.onNodeWithTag("scan_card_h1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_close_detail_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("diagnosis_verdict_hero_card").assertIsDisplayed()
    }
}
