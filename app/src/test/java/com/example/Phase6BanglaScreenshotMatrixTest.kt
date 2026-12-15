package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

private data class BanglaMatrixFrame(
    val fontScale: Float = 1.0f,
    val brightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.LIGHT
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase6BanglaScreenshotMatrixTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val bnStrings = stringsFor(AppLanguage.BANGLA)

    private val sampleFarms = listOf(
        FarmRecord(
            id = "f1",
            name = "উত্তর বোরো জমি",
            location = "বগুড়া সদর",
            primaryCrop = CropType.RICE.wireName,
            plotCount = 2,
            notes = "সেচ নিয়মিত"
        )
    )

    private val sampleScans = listOf(
        ScanRecord(
            id = "s1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            diseaseName = "পাতার ব্লাস্ট রোগ",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 86L,
            summary = "পাতায় মাকু আকৃতির দাগ দেখা যাচ্ছে।",
            immediateActions = listOf("আক্রান্ত পাতা ছাঁটাই করুন", "সুষম ইউরিয়া দিন"),
            languageCode = AppLanguage.BANGLA.code
        ),
        ScanRecord(
            id = "s2",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "আলু",
            diseaseName = "নাবি ধসা রোগ",
            healthStatus = HealthStatus.SEVERE.wireName,
            confidencePercent = 91L,
            summary = "কান্ড ও পাতায় দ্রুত কালো দাগ ছড়াচ্ছে।",
            languageCode = AppLanguage.BANGLA.code
        )
    )

    private val sampleWeather = WeatherReport(
        locationLabel = "বগুড়া",
        latitude = 24.85,
        longitude = 89.37,
        temperatureC = 29.0,
        apparentTemperatureC = 32.0,
        humidityPercent = 82,
        windSpeedKmh = 9.0,
        precipitationMm = 3.2,
        rainProbPercent = 55,
        weatherCode = 61,
        riskLevel = WeatherRiskLevel.MODERATE,
        spraySuitable = false,
        fetchedAtEpochMs = System.currentTimeMillis()
    )

    private fun runMatrix(
        screenKey: String,
        scales: List<Float>,
        modes: List<ThemeBrightnessMode>,
        verifyTree: (BanglaMatrixFrame) -> Unit,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        var frame by mutableStateOf(BanglaMatrixFrame(scales.first(), modes.first()))
        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    brightnessMode = frame.brightnessMode,
                    colorSource = ColorSource.Botanical,
                    textScale = AppTextScale.NORMAL
                )
            ) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = baseDensity.density,
                        fontScale = frame.fontScale
                    )
                ) {
                    content()
                }
            }
        }

        val outDir = File("build/reports/phase6-screenshots").apply { mkdirs() }
        for (scale in scales) {
            for (mode in modes) {
                frame = BanglaMatrixFrame(fontScale = scale, brightnessMode = mode)
                composeRule.waitForIdle()
                ShadowLooper.idleMainLooper()
                verifyTree(frame)

                val tag = "${screenKey}_bn_${scale}x_${mode.name.lowercase()}"
                val decorView = composeRule.activity.window.decorView
                assertTrue("$tag decorView width > 300", decorView.width > 300)
                assertTrue("$tag decorView height > 500", decorView.height > 500)

                val bitmap = Bitmap.createBitmap(
                    decorView.width,
                    decorView.height,
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(bitmap)
                composeRule.runOnUiThread {
                    decorView.draw(canvas)
                }

                val sampledColors = HashSet<Int>()
                val stepX = maxOf(1, bitmap.width / 24)
                val stepY = maxOf(1, bitmap.height / 24)
                for (y in 0 until bitmap.height step stepY) {
                    for (x in 0 until bitmap.width step stepX) {
                        sampledColors.add(bitmap.getPixel(x, y))
                    }
                }
                assertTrue(
                    "$tag must render visible UI contrast (got ${sampledColors.size} colors)",
                    sampledColors.size >= 4
                )

                val outFile = File(outDir, "$tag.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, stream)
                }
                assertTrue(outFile.exists() && outFile.length() > 1024L)
                bitmap.recycle()
            }
        }
    }

    @Test
    fun `bangla HomeScreen renders cleanly across 1_0x 1_3x 2_0x font scales in light and dark`() {
        runMatrix(
            screenKey = "home",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
                composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()
                composeRule.onNodeWithTag("home_scan_hero_card").assertIsDisplayed()
            }
        ) {
            HomeScreen(
                userName = "করিম মিয়া",
                strings = bnStrings,
                language = AppLanguage.BANGLA,
                farmsState = UiState.Success(sampleFarms),
                scansState = UiState.Success(sampleScans),
                isOnline = true,
                pendingCount = 0,
                isSyncingPending = false,
                onSyncPending = {},
                onStartScan = {},
                onOpenHistory = {},
                onSelectScan = {},
                weatherReport = sampleWeather,
                newUiEnabled = true
            )
        }
    }

    @Test
    fun `bangla HistoryScreen renders cleanly across 1_0x 1_3x 2_0x font scales in light and dark`() {
        runMatrix(
            screenKey = "history",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("history_list").assertIsDisplayed()
                composeRule.onNodeWithTag("scan_card_s1").assertIsDisplayed()
            }
        ) {
            HistoryScreen(
                strings = bnStrings,
                language = AppLanguage.BANGLA,
                isOnline = true,
                scansState = UiState.Success(sampleScans),
                selectedScan = null,
                followUpState = FollowUpUiState.Idle,
                onSelectScan = {},
                onDeleteScan = {},
                onAskFollowUp = { _, _ -> },
                onStartScan = {},
                paginatedScans = sampleScans
            )
        }
    }

    @Test
    fun `bangla FarmsAndGuide renders cleanly across 1_0x 1_3x 2_0x in light and dark`() {
        runMatrix(
            screenKey = "farms_guide",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("farms_list").assertIsDisplayed()
            }
        ) {
            FarmsAndGuideScreen(
                strings = bnStrings,
                language = AppLanguage.BANGLA,
                isOnline = true,
                farmsState = UiState.Success(sampleFarms),
                onSaveFarm = { _, _, _, _, _, _, cb -> cb() },
                onDeleteFarm = {},
                scansState = UiState.Success(sampleScans)
            )
        }
    }

    @Test
    fun `bangla Onboarding renders cleanly across 1_0x 1_3x 2_0x in light and dark`() {
        runMatrix(
            screenKey = "onboarding",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
            }
        ) {
            OnboardingScreen(
                language = AppLanguage.BANGLA,
                strings = bnStrings,
                onLanguageChange = {},
                onComplete = { _, _, _ -> },
                onSkip = {}
            )
        }
    }

    @Test
    fun `bangla ScanScreen renders cleanly across 1_0x 1_3x 2_0x in light and dark`() {
        val sampleBmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        runMatrix(
            screenKey = "scan",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("scan_list").assertIsDisplayed()
                composeRule.onNodeWithTag("scan_list")
                    .performScrollToNode(hasTestTag("scan_analyze_button"))
                composeRule.onNodeWithTag("scan_analyze_button").assertIsDisplayed()
            }
        ) {
            ScanScreen(
                strings = bnStrings,
                language = AppLanguage.BANGLA,
                isOnline = true,
                selectedCrop = CropType.RICE,
                selectedVariety = "",
                farmerNotes = "",
                selectedFarmId = "f1",
                farmsState = UiState.Success(sampleFarms),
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
                initialBitmap = sampleBmp
            )
        }
    }

    @Test
    fun `bangla Result screen renders cleanly across 1_0x 1_3x 2_0x in light and dark`() {
        val resultScan = sampleScans.first().copy(
            scientificName = "Magnaporthe oryzae",
            trustLevel = com.example.data.model.TrustLevel.HIGH.wireName,
            symptoms = listOf("পাতায় মাকু আকৃতির ধূসর দাগ", "কিনারা বাদামী হয়ে যাওয়া")
        )
        runMatrix(
            screenKey = "result",
            scales = listOf(1.0f, 1.3f, 2.0f),
            modes = listOf(ThemeBrightnessMode.LIGHT, ThemeBrightnessMode.DARK),
            verifyTree = {
                composeRule.onNodeWithTag("diagnosis_detail_content").assertIsDisplayed()
                composeRule.onNodeWithTag("diagnosis_verdict_hero_card").assertIsDisplayed()
            }
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DiagnosisDetailContent(
                    scan = resultScan,
                    strings = bnStrings,
                    language = AppLanguage.BANGLA,
                    onSetReminderClick = {},
                    onMarkTreatmentStarted = {},
                    onAskFollowUp = { _ -> }
                )
            }
        }
    }
}
