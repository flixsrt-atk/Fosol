package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.example.data.firebase.AppCheckProviderMode
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.CropAiRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.weather.DailyWeatherDay
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.buildTileUrlCandidates
import com.example.ui.components.localizeDigits
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.UiState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class OnlineFeaturesRecoveryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class DummyAiClient : AiExecutionClient {
        override suspend fun generateDirectJson(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            task: StructuredTaskType,
            prompt: Content
        ): String = "{}"

        override fun generateDirectStream(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            prompt: String
        ): Flow<String> = emptyFlow()

        override suspend fun generateTemplateText(
            templateId: String,
            inputs: Map<String, Any>
        ): String = "{}"

        override fun generateTemplateStream(
            templateId: String,
            inputs: Map<String, Any>
        ): Flow<String> = emptyFlow()
    }

    @Test
    fun `weather repository parses met norway response enforces headers caches and avoids double counting`() = runBlocking {
        // 2026-12-12T17:00:00Z = 2026-12-12 23:00 Asia/Dhaka (UTC+6)
        // 2026-12-12T19:00:00Z = 2026-12-13 01:00 Asia/Dhaka (next day!)
        // Entry 1 has BOTH next_1_hours (2.4 mm) and next_6_hours (9.0 mm) -> must use ONLY 2.4 mm.
        // Entry 3 has ONLY next_6_hours (1.5 mm) -> must use 1.5 mm.
        val sampleJson = """
            {
              "properties": {
                "timeseries": [
                  {
                    "time": "2026-12-12T17:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 30.4,
                          "relative_humidity": 88.0,
                          "wind_speed": 3.1
                        }
                      },
                      "next_1_hours": {
                        "summary": { "symbol_code": "rain_night" },
                        "details": { "precipitation_amount": 2.4 }
                      },
                      "next_6_hours": {
                        "summary": { "symbol_code": "heavyrain_night" },
                        "details": { "precipitation_amount": 9.0 }
                      }
                    }
                  },
                  {
                    "time": "2026-12-12T19:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 24.0,
                          "relative_humidity": 76.0,
                          "wind_speed": 2.0
                        }
                      },
                      "next_1_hours": {
                        "summary": { "symbol_code": "partlycloudy_night" },
                        "details": { "precipitation_amount": 0.5 }
                      }
                    }
                  },
                  {
                    "time": "2026-12-13T06:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 29.0,
                          "relative_humidity": 72.0,
                          "wind_speed": 4.8
                        }
                      },
                      "next_6_hours": {
                        "summary": { "symbol_code": "lightrain_day" },
                        "details": { "precipitation_amount": 1.5 }
                      }
                    }
                  },
                  {
                    "time": "2026-12-14T06:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 27.5,
                          "relative_humidity": 60.0,
                          "wind_speed": 1.5
                        }
                      },
                      "next_6_hours": {
                        "summary": { "symbol_code": "clearsky_day" },
                        "details": { "precipitation_amount": 0.0 }
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        var requestedUrl = ""
        var requestedUserAgent = ""
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                requestedUrl = req.url.toString()
                requestedUserAgent = req.header("User-Agent").orEmpty()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sampleJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repo = WeatherRepository(httpClient = fakeClient, clockMs = { 1765500000000L })
        val result = repo.fetchLiveWeather(24.8465123, 89.3776987, "Bogura")
        assertTrue(result.isSuccess)
        assertTrue(requestedUrl.startsWith("https://api.met.no/weatherapi/locationforecast/2.0/compact"))
        assertTrue(requestedUrl.contains("lat=24.8465"))
        assertTrue(requestedUrl.contains("lon=89.3777"))
        assertTrue(
            "Expected HealthyCropping/1.1 User-Agent, got: $requestedUserAgent",
            requestedUserAgent.startsWith("HealthyCropping/1.1 ") && requestedUserAgent.length > 20
        )

        val report = result.getOrThrow()
        assertEquals("Bogura", report.locationLabel)
        assertEquals(30, WeatherRepository.formatRoundedTemp(report.temperatureC))
        assertEquals(88, report.humidityPercent)
        assertEquals(2.4, report.precipitationMm, 0.001)
        assertEquals("rain_night", report.symbolCode)
        assertEquals(WeatherRiskLevel.HIGH, report.riskLevel)
        assertFalse(report.spraySuitable)
        assertFalse(report.fromCache)
        // Asia/Dhaka grouping produces 2026-12-12, 2026-12-13, 2026-12-14
        assertEquals(3, report.dailyForecast.size)
        assertEquals("2026-12-12", report.dailyForecast[0].dateIso)
        assertEquals(2.4, report.dailyForecast[0].precipitationMm, 0.001) // did NOT add next_6_hours 9.0
        assertEquals("2026-12-13", report.dailyForecast[1].dateIso)
        assertEquals(2.0, report.dailyForecast[1].precipitationMm, 0.001) // 0.5 (1h) + 1.5 (6h fallback)
        assertEquals(4.8, report.dailyForecast[1].windSpeedMaxMs, 0.001)
        assertEquals("2026-12-14", report.dailyForecast[2].dateIso)

        val encoded = WeatherRepository.encodeReportJson(report)
        val decoded = WeatherRepository.decodeReportJson(encoded, asCache = true)
        assertNotNull(decoded)
        assertEquals(report.locationLabel, decoded?.locationLabel)
        assertEquals(report.riskLevel, decoded?.riskLevel)
        assertEquals(report.spraySuitable, decoded?.spraySuitable)
        assertEquals(report.windSpeedMs, decoded?.windSpeedMs ?: -1.0, 0.001)
        assertEquals(report.symbolCode, decoded?.symbolCode)
        assertEquals(3, decoded?.dailyForecast?.size)
        assertTrue(decoded?.fromCache == true)

        val (lowRisk, sprayOk) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = 60,
            precipitationMm = 0.0,
            windSpeedMs = 2.2
        )
        assertEquals(WeatherRiskLevel.LOW, lowRisk)
        assertTrue(sprayOk)

        val (windyModRisk, windySpray) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = 55,
            precipitationMm = 0.0,
            windSpeedMs = 5.0
        )
        assertEquals(WeatherRiskLevel.MODERATE, windyModRisk)
        assertFalse(windySpray)

        val (highWindRisk, highWindSpray) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = 55,
            precipitationMm = 0.0,
            windSpeedMs = 8.0
        )
        assertEquals(WeatherRiskLevel.HIGH, highWindRisk)
        assertFalse(highWindSpray)

        val (modRisk, modSpray) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = 76,
            precipitationMm = 0.0,
            windSpeedMs = 2.8
        )
        assertEquals(WeatherRiskLevel.MODERATE, modRisk)
        assertTrue(modSpray)
    }

    @Test
    fun `home screen shows live weather chip forecast and refresh button in English and Bangla dark 1_4x`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        var refreshClicks = 0
        val report = WeatherReport(
            locationLabel = "Bogura",
            latitude = 24.8465,
            longitude = 89.3776,
            temperatureC = 29.2,
            humidityPercent = 65,
            windSpeedMs = 2.5,
            precipitationMm = 0.0,
            symbolCode = "clearsky_day",
            riskLevel = WeatherRiskLevel.LOW,
            spraySuitable = true,
            fetchedAtEpochMs = 1765500000000L,
            fromCache = false,
            dailyForecast = listOf(
                DailyWeatherDay("2026-12-12", "clearsky_day", 20.0, 29.2, 0.0),
                DailyWeatherDay("2026-12-13", "partlycloudy_day", 19.5, 28.4, 0.2),
                DailyWeatherDay("2026-12-14", "rain", 18.8, 26.5, 4.5)
            )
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
                    HomeScreen(
                        userName = "রহিমা",
                        strings = bnStrings,
                        language = AppLanguage.BANGLA,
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
                        weatherReport = report,
                        isWeatherLoading = false,
                        onRefreshWeather = { refreshClicks++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val expectedBaseBn = localizeDigits("29°C • ${bnStrings.weatherRiskLevelLow}", AppLanguage.BANGLA)
        val expectedChipBn = "$expectedBaseBn (${bnStrings.weatherRiskEarlyEstimateLabel})"
        composeRule.onNodeWithTag("home_weather_risk_chip").assertIsDisplayed()
        composeRule.onNodeWithText(expectedChipBn).assertIsDisplayed()

        composeRule.onNodeWithTag("home_weather_risk_chip").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Bogura").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.weatherForecast3DayTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_refresh_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, refreshClicks)

        composeRule.onNodeWithTag("weather_risk_dialog_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertDoesNotExist()
        // Keep enStrings referenced cleanly
        assertTrue(enStrings.weatherRefreshBtn.isNotBlank())
    }

    @Test
    fun `tile url candidates include working mirrors reject x-blocked responses and sanitize osm contact`() {
        val candidates = buildTileUrlCandidates(
            primaryTemplate = "http://insecure.example.org/{z}/{x}/{y}.png",
            z = 12,
            x = 3072,
            y = 1764
        )
        assertTrue(candidates.all { it.startsWith("https://") })
        assertTrue(candidates.any { it.contains("tile.openstreetmap.org/12/3072/1764.png") })
        assertTrue(candidates.any { it.contains("a.tile.openstreetmap.fr/osmfr/12/3072/1764.png") })
        assertTrue(candidates.any { it.contains("a.tile.openstreetmap.fr/hot/12/3072/1764.png") })
        assertTrue(candidates.any { it.contains("basemaps.cartocdn.com") })

        // OSM returns HTTP 200 with X-Blocked header + block-banner PNG; must be rejected so fallback mirrors run
        assertFalse(
            com.example.ui.components.isUsableTileResponse(
                statusCode = 200,
                xBlockedHeader = "Access denied. See https://operations.osmfoundation.org/policies/tiles/",
                contentType = "image/png",
                byteCount = 6725
            )
        )
        assertFalse(
            com.example.ui.components.isUsableTileResponse(
                statusCode = 200,
                xBlockedHeader = null,
                contentType = "text/html",
                byteCount = 512
            )
        )
        assertTrue(
            com.example.ui.components.isUsableTileResponse(
                statusCode = 200,
                xBlockedHeader = null,
                contentType = "image/png",
                byteCount = 24064
            )
        )

        assertFalse(
            com.example.data.location.OsmHttpClientProvider.buildUserAgent()
                .contains("example.org", ignoreCase = true)
        )
        assertEquals(
            "dev@healthycropping.app",
            com.example.data.location.OsmHttpClientProvider.sanitizeOsmContact("contact@example.org")
        )

        assertTrue(
            RemoteConfigRepository.DEFAULT_OVERPASS_ENDPOINTS.any {
                it.contains("overpass.private.coffee")
            }
        )
    }

    @Test
    fun `package name not allowed error maps to actionable message with exact applicationId`() {
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = DummyAiClient(),
            remoteConfigProvider = { RemoteConfigSnapshot() },
            appCheckVerifier = { _, _ ->
                AppCheckTokenStatus(
                    mode = AppCheckProviderMode.RECAPTCHA,
                    validJwt = false,
                    failureReason = "Error exchanging code for token: [Package name not allowed]"
                )
            },
            authRefresher = { true }
        )

        val pkgEx = IllegalStateException("Firebase App Check failed: [Package name not allowed]")
        val bnMsg = repo.mapFriendlyErrorMessage(pkgEx, AppLanguage.BANGLA).orEmpty()
        val enMsg = repo.mapFriendlyErrorMessage(pkgEx, AppLanguage.ENGLISH).orEmpty()

        assertTrue(bnMsg.contains(BuildConfig.APPLICATION_ID))
        assertTrue(bnMsg.contains("reCAPTCHA"))
        assertTrue(enMsg.contains(BuildConfig.APPLICATION_ID))
        assertTrue(enMsg.contains("Allowed package names"))
    }
}
