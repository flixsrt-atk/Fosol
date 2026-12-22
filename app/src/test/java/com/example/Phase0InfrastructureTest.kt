package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEvents
import com.example.analytics.AnalyticsSink
import com.example.data.model.CropType
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.LanguageRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.RemoteConfigSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.ReferenceDarkColorScheme
import com.example.ui.theme.ReferenceLightColorScheme
import com.example.ui.theme.resolveEffectiveThemePreference
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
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
class Phase0InfrastructureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AnalyticsEvents.setSinkForTesting(null)
    }

    @Test
    fun `botanical sage is the default theme with no dynamic color leaks`() = runTest {
        assertEquals(ColorSource.Botanical, AppThemePreference().colorSource)
        assertEquals(ColorSource.Botanical, ColorSource.deserialize(null))
        assertEquals(ColorSource.Botanical, ColorSource.deserialize("sage_default"))
        val loginTheme = resolveEffectiveThemePreference(
            saved = AppThemePreference(
                colorSource = ColorSource.SystemWallpaper,
                brightnessMode = ThemeBrightnessMode.DARK,
                followSystem = false
            ),
            isLoginScreen = true
        )
        assertEquals(ColorSource.SystemWallpaper, loginTheme.colorSource)
        assertEquals(ThemeBrightnessMode.DARK, loginTheme.brightnessMode)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LanguageRepository(context)
        repo.setThemePreference(AppThemePreference())
        val storedPref = repo.themePreferenceFlow.first()
        assertEquals(ColorSource.Botanical, storedPref.colorSource)

        var lightPrimary = androidx.compose.ui.graphics.Color.Unspecified
        var lightBg = androidx.compose.ui.graphics.Color.Unspecified
        var darkPrimary = androidx.compose.ui.graphics.Color.Unspecified
        var darkBg = androidx.compose.ui.graphics.Color.Unspecified

        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.LIGHT
                )
            ) {
                val cs = MaterialTheme.colorScheme
                SideEffect {
                    lightPrimary = cs.primary
                    lightBg = cs.background
                }
            }
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.DARK
                )
            ) {
                val cs = MaterialTheme.colorScheme
                SideEffect {
                    darkPrimary = cs.primary
                    darkBg = cs.background
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(ReferenceLightColorScheme.primary, lightPrimary)
        assertEquals(ReferenceLightColorScheme.background, lightBg)
        assertEquals(ReferenceDarkColorScheme.primary, darkPrimary)
        assertEquals(ReferenceDarkColorScheme.background, darkBg)
    }

    @Test
    fun `analytics events log required privacy-safe names and parameters`() {
        val loggedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
        val nonFatalCategories = mutableListOf<String>()
        val customKeys = mutableMapOf<String, String>()

        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) {
                loggedEvents += name to params
            }

            override fun setCustomKey(key: String, value: String) {
                customKeys[key] = value
            }

            override fun recordNonFatal(category: String, throwable: Throwable) {
                nonFatalCategories += category
            }
        })

        AnalyticsEvents.logScanStarted()
        AnalyticsEvents.logScanCompleted(trustLevel = "High", online = true)
        AnalyticsEvents.logScanFailed(
            reason = AnalyticsEvents.categorizeError(IOException("Unable to resolve host")),
            throwable = IOException("Unable to resolve host")
        )
        AnalyticsEvents.logTreatmentStarted()
        AnalyticsEvents.logFollowUpAdded()
        AnalyticsEvents.logReminderCreated()
        AnalyticsEvents.logNearbyOpened()
        AnalyticsEvents.logShareClicked()
        AnalyticsEvents.logCallOfficerClicked()
        AnalyticsEvents.logFeedbackGiven()
        AnalyticsEvents.logOnboardingCompleted()
        AnalyticsEvents.updateDiagnosticKeys(languageCode = "bn", isOnline = true, appCheckMode = "reCAPTCHA")

        val names = loggedEvents.map { it.first }
        assertEquals(
            listOf(
                AnalyticsEvents.EVENT_SCAN_STARTED,
                AnalyticsEvents.EVENT_SCAN_COMPLETED,
                AnalyticsEvents.EVENT_SCAN_FAILED,
                AnalyticsEvents.EVENT_TREATMENT_STARTED,
                AnalyticsEvents.EVENT_FOLLOWUP_ADDED,
                AnalyticsEvents.EVENT_REMINDER_CREATED,
                AnalyticsEvents.EVENT_NEARBY_OPENED,
                AnalyticsEvents.EVENT_SHARE_CLICKED,
                AnalyticsEvents.EVENT_CALL_OFFICER_CLICKED,
                AnalyticsEvents.EVENT_FEEDBACK_GIVEN,
                AnalyticsEvents.EVENT_ONBOARDING_COMPLETED
            ),
            names
        )

        val completedParams = loggedEvents[1].second
        assertEquals("high", completedParams[AnalyticsEvents.PARAM_TRUST_LEVEL])
        assertEquals(true, completedParams[AnalyticsEvents.PARAM_ONLINE])

        val failedParams = loggedEvents[2].second
        assertEquals("network", failedParams[AnalyticsEvents.PARAM_REASON])
        assertEquals(listOf("network"), nonFatalCategories)

        assertEquals("bn", customKeys["app_language"])
        assertEquals("true", customKeys["network_online"])
        assertEquals("reCAPTCHA", customKeys["app_check_mode"])
        assertEquals("app_check", AnalyticsEvents.categorizeError(RuntimeException("App Check 403 failed")))
        assertEquals("auth", AnalyticsEvents.categorizeError(RuntimeException("HTTP 401 unauthenticated")))
        assertEquals("quota", AnalyticsEvents.categorizeError(RuntimeException("429 quota exceeded")))
    }

    @Test
    fun `remote config repository provides safe defaults and validates fetched overrides`() = runTest {
        val fakeSource = object : RemoteConfigSource {
            var payload: Map<String, Any>? = null
            override suspend fun configureAndFetch(defaults: Map<String, Any>): Map<String, Any>? {
                assertTrue(defaults.containsKey(RemoteConfigRepository.KEY_AI_USE_TEMPLATES))
                assertTrue(defaults.containsKey(RemoteConfigRepository.KEY_OVERPASS_ENDPOINTS))
                return payload
            }

            override fun readValues(): Map<String, Any>? = payload
        }

        val repo = RemoteConfigRepository(fakeSource)
        assertEquals(RemoteConfigSnapshot(), repo.current())
        assertFalse(repo.current().aiUseTemplates)
        assertTrue(repo.current().weatherAlertsEnabled)

        fakeSource.payload = mapOf(
            RemoteConfigRepository.KEY_AI_USE_TEMPLATES to true,
            RemoteConfigRepository.KEY_AI_PRIMARY_MODEL to "gemini-4-hydrogen",
            RemoteConfigRepository.KEY_TRUST_HIGH_MIN to 80L,
            RemoteConfigRepository.KEY_TRUST_MEDIUM_MIN to 50L,
            RemoteConfigRepository.KEY_BLUR_MIN to 0.30,
            RemoteConfigRepository.KEY_DAILY_SCAN_SOFT_CAP to 25L,
            RemoteConfigRepository.KEY_TILE_URL_TEMPLATE to "http://insecure.example.com/{z}/{x}/{y}.png",
            RemoteConfigRepository.KEY_OVERPASS_ENDPOINTS to "[\"https://overpass-api.de/api/interpreter\",\"http://bad.example.com\"]",
            RemoteConfigRepository.KEY_WEATHER_ALERTS_ENABLED to false
        )

        val updated = repo.fetchAndActivateNonBlocking()
        assertTrue(updated.aiUseTemplates)
        assertEquals("gemini-4-hydrogen", updated.aiPrimaryModel)
        assertEquals(80, updated.trustHighMin)
        assertEquals(50, updated.trustMediumMin)
        assertEquals(0.30, updated.blurMin, 0.001)
        assertEquals(25, updated.dailyScanSoftCap)
        // Rejects insecure http:// tile URL back to HTTPS default
        assertEquals(RemoteConfigRepository.DEFAULT_TILE_URL_TEMPLATE, updated.tileUrlTemplate)
        // Filters out insecure http:// Overpass endpoint
        assertEquals(listOf("https://overpass-api.de/api/interpreter"), updated.overpassEndpoints)
        assertFalse(updated.weatherAlertsEnabled)
    }

    @Test
    fun `blur threshold and daily scan soft cap are wired into analyzer datastore and scan UI`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val langRepo = LanguageRepository(context)
        val firstCount = langRepo.incrementDailyScanCount()
        val secondCount = langRepo.incrementDailyScanCount()
        assertEquals(firstCount + 1, secondCount)
        assertEquals(secondCount, langRepo.dailyScanCountFlow.first())

        val blurryBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(60, 120, 60))
        }
        val sharpBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { bmp ->
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.rgb(34, 130, 48))
            val stripePaint = Paint().apply { color = Color.rgb(180, 220, 90) }
            for (i in 0 until 64 step 4) {
                canvas.drawRect(i.toFloat(), 0f, (i + 2).toFloat(), 64f, stripePaint)
            }
        }

        val blurryScore = OfflineCropAnalyzer.computeSharpnessScore(blurryBitmap)
        val sharpScore = OfflineCropAnalyzer.computeSharpnessScore(sharpBitmap)
        assertTrue("Expected flat/blurry bitmap sharpness < 0.25, was $blurryScore", blurryScore < 0.25)
        assertTrue("Expected crisp patterned bitmap sharpness >= 0.25, was $sharpScore", sharpScore >= 0.25)

        val analyzer = OfflineCropAnalyzer(context)
        val blurryReport = analyzer.analyze(blurryBitmap, CropType.RICE, blurMin = 0.25)
        val sharpReport = analyzer.analyze(sharpBitmap, CropType.RICE, blurMin = 0.25)
        assertTrue(blurryReport.isBlurry)
        assertFalse(sharpReport.isBlurry)

        val strings = stringsFor(AppLanguage.ENGLISH)
        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = CropType.RICE,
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
                    initialBitmap = blurryBitmap,
                    blurMin = 0.25,
                    dailyScanCount = 20,
                    dailyScanSoftCap = 20
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_daily_cap_banner").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("scan_blur_warning_banner"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("scan_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("scan_blur_warning_banner"))
        composeRule.onNodeWithTag("scan_blur_warning_banner").assertIsDisplayed()
    }
}
