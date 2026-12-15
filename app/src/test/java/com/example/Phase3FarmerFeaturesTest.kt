package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEvents
import com.example.analytics.AnalyticsSink
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.FeedbackReason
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
import com.example.ui.components.buildShareDiagnosisText
import com.example.ui.components.buildShareOfflineReportText
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase3FarmerFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AnalyticsEvents.setSinkForTesting(null)
    }

    @Test
    fun `share builders produce localized reports and strictly strip GPS coordinates userId and base64 image`() {
        val secretBase64 = "SECRET_BASE64_PAYLOAD_XYZ_987654"
        val secretLat = 24.847312
        val secretLon = 89.371245
        val secretUserId = "uid_private_farmer_007"

        val scan = ScanRecord(
            id = "scan_share_1",
            userId = secretUserId,
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            cropVariety = "ব্রি ধান-২৮",
            farmName = "উত্তর মাঠ",
            imageBase64 = secretBase64,
            latitude = secretLat,
            longitude = secretLon,
            diseaseName = "ধানের ব্লাস্ট",
            scientificName = "Pyricularia oryzae",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 87,
            summary = "পাতায় ডায়মন্ড আকৃতির দাগ দেখা যাচ্ছে।",
            immediateActions = listOf("অতিরিক্ত ইউরিয়া সার প্রয়োগ বন্ধ করুন"),
            recommendedProducts = listOf(
                RecommendedProduct(
                    id = "prod_1",
                    title = "ব্লাস্ট রোগ ব্যবস্থাপনা নির্দেশিকা",
                    activeIngredient = "TODO: যাচাইকৃত সক্রিয় উপাদান",
                    doseGuide = "TODO: মাত্রা",
                    waitingPeriod = "TODO: অপেক্ষার সময়",
                    verificationRequired = true
                ).toWireString()
            ),
            languageCode = "bn"
        )

        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val bnReport = buildShareDiagnosisText(scan, bnStrings, AppLanguage.BANGLA)
        assertTrue(bnReport.contains("ধানের ব্লাস্ট"))
        assertTrue(bnReport.contains("৮৭%"))
        assertTrue(bnReport.contains("১. অতিরিক্ত ইউরিয়া সার প্রয়োগ বন্ধ করুন"))
        assertTrue(bnReport.contains("ব্লাস্ট রোগ ব্যবস্থাপনা নির্দেশিকা"))
        assertTrue(bnReport.contains(bnStrings.shareReportSafetyFooter))
        assertFalse(bnReport.contains(secretLat.toString()))
        assertFalse(bnReport.contains(secretLon.toString()))
        assertFalse(bnReport.contains("24.847"))
        assertFalse(bnReport.contains("89.371"))
        assertFalse(bnReport.contains(secretUserId))
        assertFalse(bnReport.contains(secretBase64))

        val enStrings = stringsFor(AppLanguage.ENGLISH)
        val guide = AgronomyGuideCatalog.entries.first { it.cropType == CropType.RICE }
        val offlineReport = OfflinePreliminaryReport(
            cropType = CropType.RICE,
            cropVariety = "BRRI-28",
            greenHealthyPct = 64,
            yellowChlorosisPct = 20,
            darkLesionPct = 12,
            whiteMoldPct = 2,
            avgBrightnessPct = 60,
            leafCurlScorePct = 1,
            wiltingRiskPct = 1,
            confidencePercent = 74,
            inferredProfile = VisualSymptomProfile.DARK_SPOTS,
            activeProfile = VisualSymptomProfile.DARK_SPOTS,
            matchedGuides = listOf(guide),
            looksHealthy = false
        )
        val offlineText = buildShareOfflineReportText(
            report = offlineReport,
            cropType = CropType.RICE,
            farmName = "North Field",
            strings = enStrings,
            language = AppLanguage.ENGLISH
        )
        assertTrue(offlineText.contains(enStrings.shareOfflinePreliminaryNote))
        assertTrue(offlineText.contains("74%"))
        assertTrue(offlineText.contains(guide.titleEn))
        assertTrue(offlineText.contains(enStrings.shareReportSafetyFooter))
    }

    @Test
    fun `online and offline share buttons emit share_clicked analytics event and report text`() {
        val loggedEvents = mutableListOf<String>()
        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) {
                loggedEvents += name
            }

            override fun setCustomKey(key: String, value: String) = Unit
            override fun recordNonFatal(category: String, throwable: Throwable) = Unit
        })

        val strings = stringsFor(AppLanguage.ENGLISH)
        var capturedOnlineShare = ""
        val scan = ScanRecord(
            id = "scan_share_ui",
            userId = "secret_uid_99",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "Potato",
            latitude = 25.123456,
            longitude = 89.654321,
            diseaseName = "Late Blight",
            scientificName = "Phytophthora infestans",
            healthStatus = HealthStatus.SEVERE.wireName,
            confidencePercent = 82,
            trustLevel = TrustLevel.HIGH.wireName,
            summary = "Dark water-soaked lesions along leaf margins.",
            immediateActions = listOf("Remove heavily blighted foliage")
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSetReminderClick = {},
                        onMarkTreatmentStarted = {},
                        onShareReportClick = { capturedOnlineShare = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diagnosis_share_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertTrue(loggedEvents.contains(AnalyticsEvents.EVENT_SHARE_CLICKED))
        assertTrue(capturedOnlineShare.contains("Late Blight"))
        assertFalse(capturedOnlineShare.contains("25.123456"))
        assertFalse(capturedOnlineShare.contains("secret_uid_99"))
    }

    @Test
    fun `offline share button emits share_clicked analytics event and formatted text`() {
        val loggedEvents = mutableListOf<String>()
        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) {
                loggedEvents += name
            }

            override fun setCustomKey(key: String, value: String) = Unit
            override fun recordNonFatal(category: String, throwable: Throwable) = Unit
        })

        val strings = stringsFor(AppLanguage.ENGLISH)
        val guide = AgronomyGuideCatalog.entries.first { it.cropType == CropType.RICE }
        val report = OfflinePreliminaryReport(
            cropType = CropType.RICE,
            greenHealthyPct = 62,
            yellowChlorosisPct = 20,
            darkLesionPct = 14,
            whiteMoldPct = 2,
            avgBrightnessPct = 58,
            leafCurlScorePct = 1,
            wiltingRiskPct = 1,
            confidencePercent = 71,
            inferredProfile = VisualSymptomProfile.DARK_SPOTS,
            activeProfile = VisualSymptomProfile.DARK_SPOTS,
            matchedGuides = listOf(guide),
            looksHealthy = false
        )
        var capturedOfflineShare = ""

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OfflinePreliminaryCard(
                        report = report,
                        cropType = CropType.RICE,
                        farmName = "South Plot",
                        savedLocally = true,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSelectSymptom = {},
                        onShareReportClick = { capturedOfflineShare = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_share_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(AnalyticsEvents.EVENT_SHARE_CLICKED), loggedEvents)
        assertTrue(capturedOfflineShare.contains("South Plot"))
        assertTrue(capturedOfflineShare.contains("71%"))
    }

    @Test
    fun `feedback yes button shows thanks state and dispatches helpful callback`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val submissions = mutableListOf<Pair<Boolean, FeedbackReason?>>()
        val scan = ScanRecord(
            id = "scan_fb_yes",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 85,
            trustLevel = TrustLevel.HIGH.wireName,
            summary = "Test summary"
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSubmitFeedback = { helpful, reason ->
                            submissions += helpful to reason
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diagnosis_feedback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_yes_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("feedback_no_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("feedback_yes_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feedback_thanks_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.feedbackThanksPositiveDesc).assertIsDisplayed()
        assertEquals(listOf(true to null), submissions)
    }

    @Test
    fun `feedback no button opens reason chips and toggles feedback reason`() {
        val loggedEvents = mutableListOf<String>()
        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) {
                loggedEvents += name
            }

            override fun setCustomKey(key: String, value: String) = Unit
            override fun recordNonFatal(category: String, throwable: Throwable) = Unit
        })

        val strings = stringsFor(AppLanguage.ENGLISH)
        val submissions = mutableListOf<Pair<Boolean, FeedbackReason?>>()
        val scan = ScanRecord(
            id = "scan_fb_no",
            cropType = CropType.CHILI.wireName,
            cropDisplayName = "Chili",
            diseaseName = "Leaf Curl",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 76,
            trustLevel = TrustLevel.MEDIUM.wireName,
            summary = "Test summary"
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSubmitFeedback = { helpful, reason ->
                            AnalyticsEvents.logFeedbackGiven()
                            submissions += helpful to reason
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feedback_no_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feedback_thanks_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.feedbackThanksNegativeDesc).assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_reason_wrong_crop")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("feedback_reason_unclear_steps")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("feedback_reason_wrong_disease")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        // Tapping same chip again clears the reason
        composeRule.onNodeWithTag("feedback_reason_wrong_disease").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                false to null,
                false to FeedbackReason.WRONG_DISEASE,
                false to null
            ),
            submissions
        )
        assertEquals(3, loggedEvents.count { it == AnalyticsEvents.EVENT_FEEDBACK_GIVEN })
    }

    @Test
    fun `room migration 5 to 6 preserves existing v5 scans and persists saveFeedback updates`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "phase3_migration_5_6_test.db"
        context.deleteDatabase(dbName)

        val helper = object : SQLiteOpenHelper(context, dbName, null, 5) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `care_reminders` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `scanId` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `diseaseName` TEXT NOT NULL,
                        `imageThumbBase64` TEXT, `triggerAtEpochMs` INTEGER NOT NULL,
                        `repeatRule` TEXT NOT NULL, `customIntervalDays` INTEGER, `note` TEXT,
                        `status` TEXT NOT NULL, `completedAtEpochMs` INTEGER,
                        `updatedAtEpochMs` INTEGER NOT NULL, `pendingCloudSync` INTEGER NOT NULL,
                        `existsOnCloud` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scans_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `cropType` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `cropVariety` TEXT, `plantOverview` TEXT,
                        `farmerNotes` TEXT, `farmId` TEXT, `farmName` TEXT, `imageBase64` TEXT,
                        `locationLabel` TEXT, `latitude` REAL, `longitude` REAL,
                        `nearbySummary` TEXT, `nearbyAgroPlacesJson` TEXT NOT NULL,
                        `diseaseName` TEXT NOT NULL, `scientificName` TEXT NOT NULL,
                        `healthStatus` TEXT NOT NULL, `confidencePercent` INTEGER NOT NULL,
                        `summary` TEXT NOT NULL, `symptomsJson` TEXT NOT NULL,
                        `immediateActionsJson` TEXT NOT NULL, `preventionTipsJson` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL, `treatmentStartedAtEpochMs` INTEGER,
                        `parentScanId` TEXT, `lastFollowUpScanId` TEXT, `recoveryProbability` INTEGER,
                        `imageIssue` TEXT NOT NULL DEFAULT 'NONE',
                        `trustLevel` TEXT NOT NULL DEFAULT 'MEDIUM',
                        `candidateDiseasesJson` TEXT NOT NULL DEFAULT '[]',
                        `recommendedProductsJson` TEXT NOT NULL DEFAULT '[]',
                        `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        `isPendingEnrichment` INTEGER NOT NULL, `localImagePath` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_scans_cache_userId_createdAtEpochMs` ON `scans_cache` (`userId`, `createdAtEpochMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farms_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL,
                        `location` TEXT NOT NULL, `primaryCrop` TEXT NOT NULL,
                        `plotCount` INTEGER NOT NULL, `notes` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_farms_cache_userId_createdAtEpochMs` ON `farms_cache` (`userId`, `createdAtEpochMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `disease_guides` (
                        `id` TEXT NOT NULL, `cropType` TEXT NOT NULL, `severity` TEXT NOT NULL,
                        `visualProfile` TEXT NOT NULL, `titleBn` TEXT NOT NULL, `titleEn` TEXT NOT NULL,
                        `scientificName` TEXT NOT NULL, `cropLabelBn` TEXT NOT NULL, `cropLabelEn` TEXT NOT NULL,
                        `symptomsBn` TEXT NOT NULL, `symptomsEn` TEXT NOT NULL,
                        `controlBn` TEXT NOT NULL, `controlEn` TEXT NOT NULL,
                        `possibleCauseBn` TEXT NOT NULL, `possibleCauseEn` TEXT NOT NULL,
                        `preventionBn` TEXT NOT NULL, `preventionEn` TEXT NOT NULL,
                        `subCropKey` TEXT NOT NULL, `subCropLabelBn` TEXT NOT NULL, `subCropLabelEn` TEXT NOT NULL,
                        `immediateActionsBnJson` TEXT NOT NULL, `immediateActionsEnJson` TEXT NOT NULL,
                        `keywordsJson` TEXT NOT NULL, `wiltingBias` REAL NOT NULL, `curlBias` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nearby_agro_cache` (
                        `userId` TEXT NOT NULL, `locationLabel` TEXT, `latitude` REAL,
                        `longitude` REAL, `placesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL, `richPlacesJson` TEXT NOT NULL,
                        `isApproximateLocation` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO `scans_cache` (
                        `id`, `userId`, `cropType`, `cropDisplayName`, `nearbyAgroPlacesJson`,
                        `diseaseName`, `scientificName`, `healthStatus`, `confidencePercent`,
                        `summary`, `symptomsJson`, `immediateActionsJson`, `preventionTipsJson`,
                        `languageCode`, `createdAtEpochMs`, `updatedAtEpochMs`, `isPendingEnrichment`
                    ) VALUES (
                        'v5_scan_1', 'farmer_p3', 'RICE', 'ধান', '[]',
                        'ধানের ব্লাস্ট', 'Pyricularia oryzae', 'MILD', 86,
                        'V5 scan row preserved.', '[]', '[]', '[]',
                        'bn', 1700000000000, 1700000000000, 0
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.close()
        helper.close()

        val roomDb = Room.databaseBuilder(context, HealthyCroppingDatabase::class.java, dbName)
            .addMigrations(
                HealthyCroppingDatabase.MIGRATION_4_5,
                HealthyCroppingDatabase.MIGRATION_5_6,
                HealthyCroppingDatabase.MIGRATION_6_7,
                HealthyCroppingDatabase.MIGRATION_7_8,
                HealthyCroppingDatabase.MIGRATION_8_9,
                HealthyCroppingDatabase.MIGRATION_9_10
            )
            .allowMainThreadQueries()
            .build()

        try {
            val beforeFeedback = roomDb.scanCacheDao().getSnapshot("farmer_p3").first()
            assertEquals("v5_scan_1", beforeFeedback.id)
            assertNull(beforeFeedback.feedbackHelpful)
            assertNull(beforeFeedback.feedbackReason)
            assertNull(beforeFeedback.feedbackAtEpochMs)

            val feedbackTs = 1710000005000L
            roomDb.scanCacheDao().saveFeedback(
                scanId = "v5_scan_1",
                helpful = false,
                reason = FeedbackReason.UNCLEAR_STEPS.wireName,
                feedbackAtMs = feedbackTs
            )

            val afterFeedback = roomDb.scanCacheDao().getSnapshot("farmer_p3").first()
            assertEquals(false, afterFeedback.feedbackHelpful)
            assertEquals("UNCLEAR_STEPS", afterFeedback.feedbackReason)
            assertEquals(feedbackTs, afterFeedback.feedbackAtEpochMs)
            assertEquals(FeedbackReason.UNCLEAR_STEPS, afterFeedback.toDomain().feedbackReasonEnum())
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `home weather risk chip opens readiness dialog for remote config enabled and disabled states`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)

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
                    weatherAlertsEnabled = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_weather_risk_chip")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_status_pill").assertIsDisplayed()
        composeRule.onNodeWithText(enStrings.weatherRiskStatusOn).assertIsDisplayed()
        composeRule.onNodeWithText(enStrings.weatherRiskDialogDesc).assertIsDisplayed()

        composeRule.onNodeWithTag("weather_risk_dialog_close_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertDoesNotExist()
    }

    @Test
    fun `weather readiness dialog shows disabled status cleanly in Bangla dark 1_4x`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)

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
                        isOnline = false,
                        pendingCount = 0,
                        isSyncingPending = false,
                        onSyncPending = {},
                        onStartScan = {},
                        onOpenHistory = {},
                        onSelectScan = {},
                        weatherAlertsEnabled = false
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_weather_risk_chip")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.weatherRiskStatusOff).assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.weatherRiskDialogDesc).assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_dialog_close_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_risk_readiness_dialog").assertDoesNotExist()
    }
}
