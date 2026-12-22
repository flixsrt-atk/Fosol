package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.location.FallbackDaeOfficeCatalog
import com.example.data.location.UpazilaAgriOfficeCatalog
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.repository.RemoteConfigRepository
import com.example.data.weather.DailyWeatherDay
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.data.weather.WeatherRiskScorer
import com.example.debug.PlaceholderUiAudit
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.BeforeAfterRecoveryCard
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.NearbyViewMode
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.NearbyPlacesUiState
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class PartBPlaceholderRemovalTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `B1 unverified or TODO products are never shown and non-healthy scan shows cultural IPM steps plus 16123 dialer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val strings = stringsFor(AppLanguage.ENGLISH)

        // Bundled approved_products.json with verificationRequired=true / TODO titles must yield 0 verified entries
        assertTrue(ApprovedProductCatalog.loadVerifiedProducts(context).isEmpty())

        // Even if an old cached ScanRecord contains an unverified / TODO product, UI filters it out completely
        val scanWithTodoProduct = ScanRecord(
            id = "scan_b1_unverified",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Leaf Blast",
            scientificName = "Magnaporthe oryzae",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 82L,
            trustLevel = TrustLevel.HIGH.wireName,
            imageIssue = ImageIssue.NONE.wireName,
            summary = "Diamond-shaped leaf lesions present.",
            immediateActions = listOf("Drain excess field water", "Avoid extra urea top-dressing"),
            recommendedProducts = listOf(
                RecommendedProduct(
                    id = "dae_todo_rice_fungal",
                    title = "TODO: Unverified fungicide",
                    activeIngredient = "TODO",
                    doseGuide = "TODO",
                    waitingPeriod = "14 days",
                    verificationRequired = true
                ).toWireString()
            )
        )
        assertTrue(scanWithTodoProduct.parsedVerifiedRecommendedProducts().isEmpty())

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scanWithTodoProduct,
                        strings = strings,
                        language = AppLanguage.ENGLISH
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Cultural / IPM steps are visible, TODO product card is hidden, and Krishi officer + 16123 CTA appear
        composeRule.onNodeWithTag("diagnosis_actions_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("recommended_products_card").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnosis_consult_officer_callout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.resultAskOfficerProduct, substring = true).assertIsDisplayed()

        val callBtn = composeRule.onNodeWithTag("result_call_krishi_16123_btn")
        callBtn.performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        val startedIntent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertNotNull(startedIntent)
        assertEquals(Intent.ACTION_DIAL, startedIntent.action)
        assertEquals("tel:16123", startedIntent.data?.toString())
    }

    @Test
    fun `B2 placeholder DAE and upazila entries are excluded and NearbyScreen shows dae_gov_bd and 16123 fallback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val strings = stringsFor(AppLanguage.ENGLISH)

        // Bundled directories with Placeholder text or phone: null never surface
        assertTrue(FallbackDaeOfficeCatalog.loadEntries(context).isEmpty())
        assertTrue(UpazilaAgriOfficeCatalog.loadEntries(context).isEmpty())

        // Verified entries with real non-placeholder fields and phone ARE accepted
        val verifiedDaeJson = """
            [
              {
                "id": "dae_verified_bogura",
                "divisionBn": "রাজশাহী",
                "divisionEn": "Rajshahi",
                "nameBn": "উপজেলা কৃষি অফিস, বগুড়া সদর",
                "nameEn": "Upazila Agriculture Office, Bogura Sadar",
                "addressBn": "বগুড়া সদর, বগুড়া",
                "addressEn": "Bogura Sadar, Bogura",
                "latitude": 24.8465,
                "longitude": 89.3776,
                "phone": "+8801711000001",
                "verified": true
              },
              {
                "id": "dae_placeholder_dhaka",
                "divisionBn": "ঢাকা",
                "divisionEn": "Dhaka",
                "nameBn": "Placeholder DAE",
                "nameEn": "Placeholder DAE",
                "addressBn": "Placeholder address",
                "addressEn": "Placeholder address",
                "latitude": 23.75,
                "longitude": 90.38,
                "phone": null,
                "verified": false
              }
            ]
        """.trimIndent()
        val parsedOffices = FallbackDaeOfficeCatalog.parseJson(verifiedDaeJson)
        assertEquals(1, parsedOffices.size)
        assertEquals("dae_verified_bogura", parsedOffices.first().id)

        val fallbackOnlyUiState = NearbyPlacesUiState(
            places = emptyList(),
            userLatitude = 24.8465,
            userLongitude = 89.3776,
            locationLabel = "Bogura",
            usingFallbackOffices = true,
            hasLocationPermission = true
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                NearbyScreen(
                    uiState = fallbackOnlyUiState,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onRefresh = {},
                    onSelectTypeFilter = {},
                    onSelectRadiusKm = {},
                    onSelectPlace = {},
                    onPermissionResult = {},
                    onClose = {},
                    initialViewMode = NearbyViewMode.LIST,
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_dae_directory_fallback_card").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_dae_website_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        val appShadow = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        val webIntent = appShadow.nextStartedActivity
        assertNotNull(webIntent)
        assertEquals(Intent.ACTION_VIEW, webIntent.action)
        assertEquals("https://dae.gov.bd", webIntent.data?.toString())

        composeRule.onNodeWithTag("nearby_call_krishi_16123_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        val dialIntent = appShadow.nextStartedActivity
        assertNotNull(dialIntent)
        assertEquals(Intent.ACTION_DIAL, dialIntent.action)
        assertEquals("tel:16123", dialIntent.data?.toString())
    }

    @Test
    fun `B3 weather risk rules never expose raw disclaimer and UI labels risk as Early estimate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawAsset = context.assets.open("weather_risk_rules.json").bufferedReader().use { it.readText() }
        assertFalse(rawAsset.contains("\"_disclaimer\""))
        assertFalse(rawAsset.contains("PLACEHOLDER", ignoreCase = true))

        val rules = WeatherRiskScorer.loadRules(context)
        assertTrue(rules.isNotEmpty())
        assertTrue(rules.none { it.noteEn.contains("placeholder", ignoreCase = true) || it.noteBn.contains("placeholder", ignoreCase = true) })

        val enStrings = stringsFor(AppLanguage.ENGLISH)
        val report = WeatherReport(
            locationLabel = "Bogura",
            latitude = 24.85,
            longitude = 89.37,
            temperatureC = 28.0,
            humidityPercent = 84,
            windSpeedMs = 1.7,
            precipitationMm = 2.0,
            symbolCode = "rain",
            riskLevel = WeatherRiskLevel.HIGH,
            spraySuitable = false,
            fetchedAtEpochMs = 1765500000000L,
            dailyForecast = listOf(DailyWeatherDay("2026-12-12", "rain", 21.0, 28.0, 2.0))
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                HomeScreen(
                    userName = "Karim",
                    strings = enStrings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    scansState = UiState.Success(emptyList()),
                    isOnline = true,
                    pendingCount = 0,
                    isSyncingPending = false,
                    onSyncPending = {},
                    onStartScan = {},
                    onOpenHistory = {},
                    onSelectScan = {},
                    weatherAlertsEnabled = true,
                    weatherReport = report
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Early estimate", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_weather_risk_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_status_pill").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Early estimate", substring = true)
                .fetchSemanticsNodes()
                .size >= 2
        )
    }

    @Test
    fun `B4 expected AI tab is completely hidden when ai_image_preview_enabled is false and Remote Config defaults to false`() {
        val defaults = RemoteConfigRepository.inAppDefaults()
        assertEquals(false, defaults[RemoteConfigRepository.KEY_AI_IMAGE_PREVIEW_ENABLED])

        val strings = stringsFor(AppLanguage.BANGLA)
        val sampleScan = ScanRecord(
            id = "scan_b4_preview",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            diseaseName = "ধানের ব্লাস্ট",
            healthStatus = HealthStatus.MILD.wireName,
            recoveryProbability = 74
        )

        // With default flag (false), "সম্ভাব্য (AI)" tab and unavailable notice are completely hidden
        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BeforeAfterRecoveryCard(
                        scan = sampleScan,
                        followUpScan = null,
                        strings = strings,
                        language = AppLanguage.BANGLA,
                        aiImagePreviewEnabled = false
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("before_after_mode_actual").assertIsDisplayed()
        composeRule.onNodeWithTag("before_after_mode_expected").assertDoesNotExist()
        composeRule.onNodeWithTag("before_after_expected_spark_notice").assertDoesNotExist()
        composeRule.onNodeWithText("সম্ভাব্য (AI)").assertDoesNotExist()
    }

    @Test
    fun `B4 expected AI tab appears when ai_image_preview_enabled Remote Config flag is true`() {
        val strings = stringsFor(AppLanguage.BANGLA)
        val sampleScan = ScanRecord(
            id = "scan_b4_enabled",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            diseaseName = "ধানের ব্লাস্ট",
            healthStatus = HealthStatus.MILD.wireName,
            recoveryProbability = 74
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BeforeAfterRecoveryCard(
                        scan = sampleScan,
                        followUpScan = null,
                        strings = strings,
                        language = AppLanguage.BANGLA,
                        aiImagePreviewEnabled = true
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("before_after_mode_expected").assertIsDisplayed()
    }

    @Test
    fun `B5 debug placeholder audit passes on live UI strings and assets and fails loudly on placeholder tokens`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val violations = PlaceholderUiAudit.runFullAudit(context)
        assertTrue("Unexpected placeholder violations: $violations", violations.isEmpty())

        // Should succeed without throwing when debug build check runs on clean strings/assets
        PlaceholderUiAudit.assertNoPlaceholdersInDebug(context, isDebugBuild = true)

        // Scanning text with TODO / PLACEHOLDER / dae_todo must fail loudly
        val syntheticViolations = PlaceholderUiAudit.auditTexts(
            mapOf(
                "item_todo" to "TODO: verify product dose",
                "item_placeholder" to "Placeholder Upazila Office",
                "item_dae_todo" to "dae_todo_rice_fungal",
                "item_clean" to "Early estimate for Rice Blast"
            )
        )
        assertEquals(3, syntheticViolations.size)
        assertTrue(syntheticViolations.any { it.contains("item_todo") })
        assertTrue(syntheticViolations.any { it.contains("item_placeholder") })
        assertTrue(syntheticViolations.any { it.contains("item_dae_todo") })
    }
}
