package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2ScanFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testBitmap(): Bitmap =
        Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    @Test
    fun `photo first scan screen shows capture card first and collapses optional details`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farms = listOf(
            FarmRecord(id = "f1", name = "East Paddy", primaryCrop = CropType.RICE.wireName)
        )
        var selectedCrop by mutableStateOf(CropType.RICE)

        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = selectedCrop,
                    selectedVariety = "",
                    farmerNotes = "",
                    selectedFarmId = null,
                    farmsState = UiState.Success(farms),
                    diagnosisState = DiagnosisUiState.Idle,
                    followUpState = FollowUpUiState.Idle,
                    onSelectCrop = { selectedCrop = it },
                    onUpdateVariety = {},
                    onUpdateFarmerNotes = {},
                    onSelectFarm = {},
                    onAnalyzePhoto = { _, _, _, _, _ -> },
                    onRefineOfflineSymptom = {},
                    onAskFollowUp = { _, _ -> },
                    onResetScan = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Capture card is displayed immediately at the top without scrolling
        composeRule.onNodeWithTag("scan_photo_card").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_viewfinder_placeholder").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_take_photo_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("scan_pick_gallery_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Optional details are collapsed initially to reduce cognitive clutter
        composeRule.onNodeWithTag("scan_farm_chip_f1").assertDoesNotExist()
        composeRule.onNodeWithTag("scan_farmer_notes_input").assertDoesNotExist()

        // Expanding reveals Farm, Variety, and Farmer notes
        composeRule.onNodeWithTag("scan_list")
            .performScrollToNode(hasTestTag("scan_optional_details_toggle"))
        composeRule.onNodeWithTag("scan_optional_details_toggle")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_list")
            .performScrollToNode(hasTestTag("scan_farmer_notes_input"))
        composeRule.onNodeWithTag("scan_farm_chip_f1").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_variety_auto_detect").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_farmer_notes_input").assertIsDisplayed()
    }

    @Test
    fun `photo loaded reveals single primary analyze CTA and forwards optional context`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farm = FarmRecord(id = "f1", name = "North Field", primaryCrop = CropType.POTATO.wireName)
        var analyzedCrop: CropType? = null
        var analyzedVariety: String? = null
        var analyzedNotes: String? = null
        var analyzedFarm: FarmRecord? = null

        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = CropType.POTATO,
                    selectedVariety = "Diamant",
                    farmerNotes = "Dark spots on lower leaf",
                    selectedFarmId = "f1",
                    farmsState = UiState.Success(listOf(farm)),
                    diagnosisState = DiagnosisUiState.Idle,
                    followUpState = FollowUpUiState.Idle,
                    onSelectCrop = {},
                    onUpdateVariety = {},
                    onUpdateFarmerNotes = {},
                    onSelectFarm = {},
                    onAnalyzePhoto = { _, crop, variety, notes, f ->
                        analyzedCrop = crop
                        analyzedVariety = variety
                        analyzedNotes = notes
                        analyzedFarm = f
                    },
                    onRefineOfflineSymptom = {},
                    onAskFollowUp = { _, _ -> },
                    onResetScan = {},
                    initialBitmap = testBitmap()
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_photo_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_analyze_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(CropType.POTATO, analyzedCrop)
        assertEquals("Diamant", analyzedVariety)
        assertEquals("Dark spots on lower leaf", analyzedNotes)
        assertEquals("f1", analyzedFarm?.id)
    }

    @Test
    fun `offline auto lens shows notice and switches cleanly to manual crop selection`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        var selectedCrop by mutableStateOf(CropType.AUTO)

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
                    ScanScreen(
                        strings = bnStrings,
                        language = AppLanguage.BANGLA,
                        isOnline = false,
                        selectedCrop = selectedCrop,
                        selectedVariety = "",
                        farmerNotes = "",
                        selectedFarmId = null,
                        farmsState = UiState.Success(emptyList()),
                        diagnosisState = DiagnosisUiState.Idle,
                        followUpState = FollowUpUiState.Idle,
                        onSelectCrop = { selectedCrop = it },
                        onUpdateVariety = {},
                        onUpdateFarmerNotes = {},
                        onSelectFarm = {},
                        onAnalyzePhoto = { _, _, _, _, _ -> },
                        onRefineOfflineSymptom = {},
                        onAskFollowUp = { _, _ -> },
                        onResetScan = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_offline_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_list")
            .performScrollToNode(hasTestTag("scan_auto_lens_offline_card"))
        composeRule.onNodeWithTag("scan_auto_lens_offline_card").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_switch_manual_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertTrue(selectedCrop != CropType.AUTO)
        composeRule.onNodeWithTag("scan_crop_rice").assertIsDisplayed()
    }
}
