package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2FarmsAndGuideTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `farms tab shows linked scan count confirms before delete and saves farm`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farms = listOf(
            FarmRecord(
                id = "f1",
                name = "North Rice Plot",
                location = "Bogura Sadar",
                primaryCrop = CropType.RICE.wireName,
                plotCount = 2,
                notes = "Lowland"
            )
        )
        val scans = listOf(
            ScanRecord(
                id = "s1",
                farmId = "f1",
                farmName = "North Rice Plot",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Rice Blast",
                healthStatus = HealthStatus.MILD.wireName,
                summary = "Leaf spots"
            )
        )
        var deletedId: String? = null
        var savedName: String? = null

        composeRule.setContent {
            HealthyCroppingTheme {
                FarmsAndGuideScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(farms),
                    scansState = UiState.Success(scans),
                    onSaveFarm = { _, name, _, _, _, _, onComplete ->
                        savedName = name
                        onComplete()
                    },
                    onDeleteFarm = { deletedId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("farms_count_pill")
            .assertIsDisplayed()
            .assertTextContains("1 farms")
        composeRule.onNodeWithTag("farm_card_f1").assertIsDisplayed()
        composeRule.onNodeWithTag("farm_scans_badge_f1")
            .assertIsDisplayed()
            .assertTextContains("1 scans")

        // Delete prompts confirmation dialog first
        composeRule.onNodeWithTag("farm_delete_f1")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertNull(deletedId)
        composeRule.onNodeWithTag("farm_delete_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("farm_confirm_delete_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("f1", deletedId)

        // Add farm dialog saves cleanly
        composeRule.onNodeWithTag("add_farm_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("farm_name_input").performTextInput("South Plot")
        composeRule.onNodeWithTag("farm_save_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("South Plot", savedName)
    }

    @Test
    fun `disease guide filters search shows reset CTA and expands details in Bangla dark 1_4x`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val subsetGuides = AgronomyGuideCatalog.entries.take(3)
        val firstGuide = subsetGuides.first()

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
                    FarmsAndGuideScreen(
                        strings = bnStrings,
                        language = AppLanguage.BANGLA,
                        farmsState = UiState.Success(emptyList()),
                        diseaseGuides = subsetGuides,
                        onSaveFarm = { _, _, _, _, _, _, onComplete -> onComplete() },
                        onDeleteFarm = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("segment_disease_guide")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guide_count_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("guide_card_${firstGuide.id}").assertIsDisplayed()

        // Secondary cause + nearby details start collapsed and toggle cleanly
        composeRule.onNodeWithTag("guide_nearby_box_${firstGuide.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("guide_list")
            .performScrollToNode(hasTestTag("guide_details_toggle_${firstGuide.id}"))
        composeRule.onNodeWithTag("guide_details_toggle_${firstGuide.id}")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guide_nearby_box_${firstGuide.id}")
            .performScrollTo()
            .assertIsDisplayed()

        // No-match search shows calm reset card and clears cleanly
        composeRule.onNodeWithTag("guide_search_input").performTextInput("zzz_nomatch")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guide_filter_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("guide_clear_filters_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guide_card_${firstGuide.id}").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h720dp-320dpi")
    fun `expanded tablet displays supporting pane for both farms and disease guide`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val subsetGuides = AgronomyGuideCatalog.entries.take(2)

        composeRule.setContent {
            HealthyCroppingTheme {
                FarmsAndGuideScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    diseaseGuides = subsetGuides,
                    onSaveFarm = { _, _, _, _, _, _, onComplete -> onComplete() },
                    onDeleteFarm = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Farms segment two-pane layout
        composeRule.onNodeWithTag("farms_list").assertIsDisplayed()
        composeRule.onNodeWithTag("farms_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("farms_supporting_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("farms_before_after_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("cached_nearby_agro_card").assertIsDisplayed()

        // Disease Guide segment two-pane layout
        composeRule.onNodeWithTag("segment_disease_guide").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guide_list").assertIsDisplayed()
        composeRule.onNodeWithTag("guide_supporting_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("cached_nearby_agro_card").assertIsDisplayed()
    }
}
