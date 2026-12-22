package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.OfflinePreliminaryCard
import com.example.ui.theme.HealthyCroppingTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2ResultScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `high trust diagnosis shows verdict actions safety line and collapses secondary details`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val scan = ScanRecord(
            id = "scan-1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            scientificName = "Magnaporthe oryzae",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 88,
            trustLevel = TrustLevel.HIGH.wireName,
            imageIssue = ImageIssue.NONE.wireName,
            summary = "Spindle-shaped lesions visible on upper leaves.",
            plantOverview = "Paddy crop at tillering stage.",
            symptoms = listOf("Diamond-shaped grey spots on leaves"),
            immediateActions = listOf("Drain excess standing water", "Remove heavily infected leaves"),
            preventionTips = listOf("Avoid excessive urea top-dressing"),
            recommendedProducts = listOf(
                RecommendedProduct(
                    id = "verified_tricyclazole",
                    title = "Rice Blast Fungicide Guide",
                    activeIngredient = "Tricyclazole 75% WP",
                    doseGuide = "0.6 g/L water",
                    waitingPeriod = "14 days",
                    verificationRequired = false
                ).toWireString()
            )
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSetReminderClick = {},
                        onMarkTreatmentStarted = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // High trust verdict card shown; Retake gate hidden
        composeRule.onNodeWithTag("diagnosis_verdict_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("retake_photo_card").assertDoesNotExist()

        // Action-first ordering and safety callout visible
        composeRule.onNodeWithTag("diagnosis_actions_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("recommended_products_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_safety_line").performScrollTo().assertIsDisplayed()

        // Symptoms, prevention tips, and plant overview are collapsed behind toggle
        composeRule.onNodeWithText("Paddy crop at tillering stage.").assertDoesNotExist()
        composeRule.onNodeWithText("Diamond-shaped grey spots on leaves").assertDoesNotExist()
        composeRule.onNodeWithText("Avoid excessive urea top-dressing").assertDoesNotExist()

        // Expanding reveals overview, symptoms, and prevention
        composeRule.onNodeWithTag("diagnosis_more_details_toggle")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Paddy crop at tillering stage.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Diamond-shaped grey spots on leaves").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Avoid excessive urea top-dressing").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `low trust hides hero verdict and severe empty products shows officer callout`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val scan = ScanRecord(
            id = "scan-low",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "Potato",
            diseaseName = "Suspected Late Blight",
            healthStatus = HealthStatus.SEVERE.wireName,
            confidencePercent = 42,
            trustLevel = TrustLevel.LOW.wireName,
            imageIssue = ImageIssue.NONE.wireName,
            summary = "Blurry frame makes lesion borders hard to confirm.",
            immediateActions = listOf("Inspect nearby plants cleanly in daylight")
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onRetakePhotoClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diagnosis_verdict_hero_card").assertDoesNotExist()
        composeRule.onNodeWithTag("retake_photo_card").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_low_trust_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_consult_officer_callout")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `offline rough check shows badge and expands metrics grid cleanly in Bangla dark 1_4x`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val guideEntry = AgronomyGuideCatalog.entries.first { it.cropType == CropType.RICE }
        val report = OfflinePreliminaryReport(
            cropType = CropType.RICE,
            greenHealthyPct = 68,
            yellowChlorosisPct = 18,
            darkLesionPct = 10,
            whiteMoldPct = 2,
            avgBrightnessPct = 62,
            leafCurlScorePct = 1,
            wiltingRiskPct = 1,
            confidencePercent = 74,
            inferredProfile = VisualSymptomProfile.DARK_SPOTS,
            activeProfile = VisualSymptomProfile.DARK_SPOTS,
            matchedGuides = listOf(guideEntry),
            looksHealthy = false
        )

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
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        OfflinePreliminaryCard(
                            report = report,
                            cropType = CropType.RICE,
                            farmName = "পূর্বের মাঠ",
                            savedLocally = true,
                            strings = bnStrings,
                            language = AppLanguage.BANGLA,
                            onSelectSymptom = {},
                            onSetCareReminder = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_preliminary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_rough_check_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_primary_match_card").performScrollTo().assertIsDisplayed()

        // Metrics grid is collapsed behind toggle initially
        composeRule.onNodeWithTag("offline_metrics_grid").assertDoesNotExist()

        composeRule.onNodeWithTag("offline_metrics_toggle")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_metrics_grid")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
