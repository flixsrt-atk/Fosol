package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.ReminderStatus
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.BeforeAfterRecoveryCard
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2OnboardingAndAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `onboarding supports 3-step completion with crops district and optional farm`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var completedDistrict = ""
        var completedCrops = emptySet<String>()
        var completedFarm = ""

        composeRule.setContent {
            HealthyCroppingTheme {
                OnboardingScreen(
                    language = AppLanguage.ENGLISH,
                    strings = strings,
                    onLanguageChange = {},
                    onComplete = { district, crops, farmName ->
                        completedDistrict = district
                        completedCrops = crops
                        completedFarm = farmName
                    },
                    onSkip = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_district_input").performTextInput("Bogura")
        composeRule.onNodeWithTag("onboarding_crop_rice").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_farm_name_input").performTextInput("East Plot")
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Bogura", completedDistrict)
        assertTrue(CropType.RICE.wireName in completedCrops)
        assertEquals("East Plot", completedFarm)
    }

    @Test
    fun `scan camera capture shows contextual rationale before opening camera`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var rationaleMarked = false

        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = CropType.AUTO,
                    selectedVariety = "",
                    farmerNotes = "",
                    selectedFarmId = null,
                    farmsState = UiState.Success(emptyList()),
                    diagnosisState = DiagnosisUiState.Idle,
                    followUpState = FollowUpUiState.Idle,
                    onSelectCrop = {},
                    onUpdateVariety = {},
                    onUpdateFarmerNotes = {},
                    onSelectFarm = {},
                    onAnalyzePhoto = { _, _, _, _, _ -> },
                    onRefineOfflineSymptom = {},
                    onAskFollowUp = { _, _ -> },
                    onResetScan = {},
                    cameraRationaleShown = false,
                    onMarkCameraRationaleShown = { rationaleMarked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_take_photo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_camera_rationale_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_rationale_dismiss_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_camera_rationale_dialog").assertDoesNotExist()
        org.junit.Assert.assertFalse(rationaleMarked)

        composeRule.onNodeWithTag("scan_take_photo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_camera_rationale_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_rationale_confirm_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(rationaleMarked)
        composeRule.onNodeWithTag("scan_camera_rationale_dialog").assertDoesNotExist()
    }

    @Test
    fun `result screen enforces CTA hierarchy checkable steps cause accordion and agronomist sheet at 2_0x Bangla`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val scan = ScanRecord(
            id = "scan-bn-1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            diseaseName = "ব্লাস্ট রোগ",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 86,
            trustLevel = TrustLevel.HIGH.wireName,
            imageIssue = ImageIssue.NONE.wireName,
            summary = "ছত্রাকজনিত দাগ",
            symptoms = listOf("পাতায় মাকু আকৃতির দাগ"),
            immediateActions = listOf("আক্রান্ত পাতা সরান", "জমি পরিষ্কার রাখুন", "পানি নিয়ন্ত্রণ করুন", "অতিরিক্ত ধাপ"),
            preventionTips = listOf("সুষম সার ব্যবহার করুন")
        )
        var checkedSteps by mutableStateOf(emptySet<Int>())

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
                LocalReduceMotion provides true
            ) {
                HealthyCroppingTheme(
                    themePreference = AppThemePreference(
                        colorSource = ColorSource.Botanical,
                        brightnessMode = ThemeBrightnessMode.DARK,
                        textScale = AppTextScale.NORMAL
                    )
                ) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        DiagnosisDetailContent(
                            scan = scan,
                            strings = bnStrings,
                            language = AppLanguage.BANGLA,
                            onSetReminderClick = {},
                            onMarkTreatmentStarted = {},
                            onAskFollowUp = { _ -> },
                            checkedActionSteps = checkedSteps,
                            onToggleActionStepDone = { idx ->
                                checkedSteps = if (idx in checkedSteps) checkedSteps - idx else checkedSteps + idx
                            }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Primary Start treatment, Secondary Reminder, Icon buttons Read Aloud & Share
        composeRule.onNodeWithTag("mark_treated_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("set_care_reminder_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("diagnosis_read_aloud_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("diagnosis_share_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Checkable "What to do now" capped at 3 steps with accessibility semantics
        composeRule.onNodeWithTag("diagnosis_action_step_0")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("diagnosis_action_step_2").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_action_step_3").assertDoesNotExist()
        assertTrue(0 in checkedSteps)

        // Cause is inside collapsible More Details
        composeRule.onNodeWithTag("diagnosis_cause_section").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnosis_more_details_toggle")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnosis_cause_section")
            .performScrollTo()
            .assertIsDisplayed()

        // Agronomist Q&A is behind bottom sheet button
        composeRule.onNodeWithTag("diagnosis_followup_card").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnosis_ask_agronomist_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnosis_followup_card").assertIsDisplayed()
    }

    @Test
    fun `recovery card shows percentage once and renders 4_8 recovery timeline strip`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val nowMs = System.currentTimeMillis()
        val scan1 = ScanRecord(
            id = "s1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            healthStatus = HealthStatus.MILD.wireName,
            recoveryProbability = 75,
            createdAt = Timestamp(Date(nowMs - 3L * 24 * 60 * 60 * 1000))
        )
        val scan2 = ScanRecord(
            id = "s2",
            parentScanId = "s1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast Follow-up",
            healthStatus = HealthStatus.HEALTHY.wireName,
            recoveryProbability = 75,
            createdAt = Timestamp(Date(nowMs))
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                BeforeAfterRecoveryCard(
                    scan = scan1,
                    followUpScan = scan2,
                    strings = strings,
                    timelineScans = listOf(scan1, scan2),
                    language = AppLanguage.ENGLISH
                )
            }
        }
        composeRule.waitForIdle()

        // 75% should appear only once (inside ring)
        val percentNodes = composeRule.onAllNodes(
            hasTestTag("recovery_percentage_ring").or(
                androidx.compose.ui.test.hasText("75%")
            )
        ).fetchSemanticsNodes()
        val text75Nodes = composeRule.onAllNodes(androidx.compose.ui.test.hasText("75%"))
            .fetchSemanticsNodes()
        assertEquals(1, text75Nodes.size)
        assertTrue(percentNodes.isNotEmpty())

        composeRule.onNodeWithTag("recovery_timeline_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_node_s1").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_node_s2").assertIsDisplayed()
    }

    @Test
    fun `history groups This week vs Earlier shows skeleton loading and retry on error`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val nowMs = System.currentTimeMillis()
        val scans = listOf(
            ScanRecord(
                id = "recent_1",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Leaf Spot",
                healthStatus = HealthStatus.MILD.wireName,
                createdAt = Timestamp(Date(nowMs - 24L * 60 * 60 * 1000))
            ),
            ScanRecord(
                id = "old_1",
                cropType = CropType.POTATO.wireName,
                cropDisplayName = "Potato",
                diseaseName = "Late Blight",
                healthStatus = HealthStatus.SEVERE.wireName,
                createdAt = Timestamp(Date(nowMs - 14L * 24 * 60 * 60 * 1000))
            )
        )
        var state by mutableStateOf<UiState<List<ScanRecord>>>(UiState.Loading)
        var retried = false

        composeRule.setContent {
            HealthyCroppingTheme {
                HistoryScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    scansState = state,
                    selectedScan = null,
                    followUpState = FollowUpUiState.Idle,
                    onSelectScan = {},
                    onDeleteScan = {},
                    onAskFollowUp = { _, _ -> },
                    onStartScan = {},
                    onRetry = { retried = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_loading_skeleton").assertIsDisplayed()

        state = UiState.Error("Offline load error")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_retry_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(retried)

        state = UiState.Success(scans)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_list")
            .performScrollToNode(hasTestTag("history_group_this_week"))
        composeRule.onNodeWithTag("history_group_this_week").assertIsDisplayed()
        composeRule.onNodeWithTag("history_list")
            .performScrollToNode(hasTestTag("history_group_earlier"))
        composeRule.onNodeWithTag("history_group_earlier").assertIsDisplayed()
    }

    @Test
    fun `farm card shows open plans count and risk chip with TalkBack contentDescription`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farm = FarmRecord(
            id = "f_risk",
            name = "River Plot",
            primaryCrop = CropType.POTATO.wireName,
            plotCount = 3
        )
        val scan = ScanRecord(
            id = "s_risk",
            farmId = "f_risk",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "Potato",
            diseaseName = "Late Blight",
            healthStatus = HealthStatus.SEVERE.wireName
        )
        val reminder = CareReminder(
            id = "r_open",
            scanId = "s_risk",
            status = ReminderStatus.PENDING.wireName,
            triggerAtEpochMs = System.currentTimeMillis() + 3_600_000L
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                FarmsAndGuideScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(listOf(farm)),
                    scansState = UiState.Success(listOf(scan)),
                    allReminders = listOf(reminder),
                    onSaveFarm = { _, _, _, _, _, _, onDone -> onDone() },
                    onDeleteFarm = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("farm_open_plans_f_risk").assertIsDisplayed()
        composeRule.onNodeWithTag("farm_risk_chip_f_risk").assertIsDisplayed()
        val riskSemantics = composeRule.onNodeWithTag("farm_risk_chip_f_risk").fetchSemanticsNode()
        val textContent = riskSemantics.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ")
        assertTrue(textContent.contains(strings.farmRiskHigh))
    }
}
