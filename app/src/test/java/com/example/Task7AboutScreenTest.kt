package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage
import com.example.data.units.AreaUnit
import com.example.data.units.LocalUnitSettings
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CC_BY_4_0_URL
import com.example.ui.theme.HealthyCroppingTheme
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
class Task7AboutScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `about screen shows profile farms version font licenses and met norway link`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farms = listOf(
            FarmRecord(
                id = "f1",
                name = "North Field",
                primaryCrop = CropType.RICE.wireName,
                areaValue = 2.5,
                areaUnit = AreaUnit.BIGHA.wireName,
                growthStage = GrowthStage.VEGETATIVE.wireName
            ),
            FarmRecord(
                id = "f2",
                name = "South Plot",
                primaryCrop = CropType.POTATO.wireName,
                areaValue = null,
                areaUnit = null,
                growthStage = GrowthStage.FLOWERING.wireName
            )
        )
        var openedUrl: String? = null
        var backClicks = 0

        composeRule.setContent {
            HealthyCroppingTheme {
                AboutScreen(
                    userName = "Ayesha Rahman",
                    userEmail = "ayesha@example.com",
                    userPhotoUrl = null,
                    farmsState = UiState.Success(farms),
                    localUnitSettings = LocalUnitSettings(areaUnit = AreaUnit.BIGHA),
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onBack = { backClicks++ },
                    onAddFarm = {},
                    onOpenUrl = { openedUrl = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("about_back_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, backClicks)

        composeRule.onNodeWithText("Ayesha Rahman").assertIsDisplayed()
        composeRule.onNodeWithText("ayesha@example.com").assertIsDisplayed()
        composeRule.onNodeWithTag("about_total_farms_count").assertIsDisplayed()
        composeRule.onNodeWithText("2 farms").assertIsDisplayed()

        composeRule.onNodeWithText("North Field").assertIsDisplayed()
        composeRule.onNodeWithText("2.5 Bigha", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(GrowthStage.VEGETATIVE.label(strings), substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("South Plot").assertIsDisplayed()
        composeRule.onNodeWithText(strings.aboutAreaNotSet, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(GrowthStage.FLOWERING.label(strings), substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("about_app_version_row").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("about_weather_credit_row")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(CC_BY_4_0_URL, openedUrl)

        composeRule.onNodeWithTag("about_font_licenses_row")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("font_licenses_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("font_license_google_sans_flex").assertIsDisplayed()
        composeRule.onNodeWithTag("font_license_kalpurush").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `about screen shows localized empty state and invokes add farm callback`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        var addFarmClicked = false

        composeRule.setContent {
            HealthyCroppingTheme {
                AboutScreen(
                    userName = "করিম মিয়া",
                    userEmail = "karim@example.com",
                    userPhotoUrl = null,
                    farmsState = UiState.Success(emptyList()),
                    localUnitSettings = LocalUnitSettings(),
                    strings = bnStrings,
                    language = AppLanguage.BANGLA,
                    onBack = {},
                    onAddFarm = { addFarmClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("about_farms_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.farmEmptyTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("about_add_farm_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(addFarmClicked)
    }
}
