package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEvents
import com.example.analytics.AnalyticsSink
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.ScanCacheEntity
import com.example.data.model.CandidateDisease
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.offline.ApprovedProductEntry
import com.example.data.offline.DiagnosisTrustEvaluator
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.offline.ImageQualityAnalyzer
import com.example.data.offline.ImageQualityConfig
import com.example.data.offline.ImageQualityHint
import com.example.data.offline.ImageQualityStatus
import com.example.data.offline.LiteRtCropClassifier
import com.example.data.offline.OfflineClassifierEvalHarness
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.PerceptualPhotoHash
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.TreatmentPlanGenerator
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.CropAiRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.data.repository.executeWithExponentialBackoff
import com.example.data.weather.DailyWeatherDay
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherRiskLevel
import com.example.data.weather.WeatherRiskScorer
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.google.firebase.Timestamp
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5AlgorithmsAndMlTest {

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

    @After
    fun tearDown() {
        AnalyticsEvents.setSinkForTesting(null)
    }

    // -------------------------------------------------------------------------
    // 5.1 ImageQualityAnalyzer
    // -------------------------------------------------------------------------

    @Test
    fun `image quality analyzer downscales to 256 long edge and classifies blur exposure and subject`() {
        // 1. High-detail centered green leaf pattern -> OK & downscaled to 256px long edge
        val sharpW = 512
        val sharpH = 384
        val sharpPixels = IntArray(sharpW * sharpH) { idx ->
            val x = idx % sharpW
            val y = idx / sharpW
            if (((x / 4) + (y / 4)) % 2 == 0) {
                Color.rgb(34, 138, 48)
            } else {
                Color.rgb(88, 186, 86)
            }
        }
        val okRes = ImageQualityAnalyzer.analyzePixels(sharpPixels, sharpW, sharpH)
        assertEquals(256, okRes.metrics.analyzedWidth)
        assertEquals(192, okRes.metrics.analyzedHeight)
        assertEquals(ImageQualityStatus.OK, okRes.status)
        assertTrue(okRes.hints.isEmpty())
        assertTrue(okRes.metrics.centerPlantRatio >= 0.9)

        // 2. Uniform green low-detail image -> TOO_BLURRY
        val blurryPixels = IntArray(128 * 128) { Color.rgb(62, 138, 66) }
        val blurryRes = ImageQualityAnalyzer.analyzePixels(blurryPixels, 128, 128)
        assertEquals(ImageQualityStatus.POOR, blurryRes.status)
        assertTrue(ImageQualityHint.TOO_BLURRY in blurryRes.hints)

        // 3. Very dark textured image -> TOO_DARK
        val darkPixels = IntArray(128 * 128) { idx ->
            val v = if (idx % 2 == 0) 6 else 14
            Color.rgb(v, v + 4, v)
        }
        val darkRes = ImageQualityAnalyzer.analyzePixels(darkPixels, 128, 128)
        assertTrue(ImageQualityHint.TOO_DARK in darkRes.hints)
        assertTrue(darkRes.metrics.meanLuma < 42.0)

        // 4. Overexposed white washout -> TOO_BRIGHT
        val brightPixels = IntArray(128 * 128) { Color.rgb(248, 248, 248) }
        val brightRes = ImageQualityAnalyzer.analyzePixels(brightPixels, 128, 128)
        assertTrue(ImageQualityHint.TOO_BRIGHT in brightRes.hints)
        assertTrue(brightRes.metrics.brightPixelShare > 0.9)

        // 5. Blue concrete/sky checkerboard (no plant colors in center 60%) -> NOT_A_PLANT
        val nonPlantPixels = IntArray(128 * 128) { idx ->
            val x = idx % 128
            val y = idx / 128
            if (((x / 4) + (y / 4)) % 2 == 0) Color.rgb(70, 120, 210) else Color.rgb(160, 185, 225)
        }
        val nonPlantRes = ImageQualityAnalyzer.analyzePixels(nonPlantPixels, 128, 128)
        assertTrue(ImageQualityHint.NOT_A_PLANT in nonPlantRes.hints)

        // 6. Small green patch (8% of center 60%) on textured neutral gray -> TOO_FAR
        val farW = 100
        val farH = 100
        val farPixels = IntArray(farW * farH) { idx ->
            val x = idx % farW
            val y = idx / farW
            val inTinyLeaf = x in 45..54 && y in 45..52 // tiny ~2.2% of center? Wait: center is 20..80 (60x60=3600).
            // Need between 3% (108 px) and 12% (432 px): 16x16 = 256 px (~7.1% of 3600)
            val inCenterPatch = x in 42..57 && y in 42..57
            if (inCenterPatch) {
                if ((x + y) % 2 == 0) Color.rgb(40, 145, 52) else Color.rgb(75, 175, 80)
            } else {
                if (((x / 3) + (y / 3)) % 2 == 0) Color.rgb(120, 120, 120) else Color.rgb(185, 185, 185)
            }
        }
        val farRes = ImageQualityAnalyzer.analyzePixels(farPixels, farW, farH)
        assertTrue(
            "Expected TOO_FAR, got ${farRes.hints} (ratio=${farRes.metrics.centerPlantRatio})",
            ImageQualityHint.TOO_FAR in farRes.hints
        )

        // 7. RemoteConfigSnapshot threshold overrides propagate cleanly
        val snapshot = RemoteConfigRepository.parseSnapshot(
            mapOf(
                RemoteConfigRepository.KEY_QUALITY_LAPLACIAN_MIN to 50.0,
                RemoteConfigRepository.KEY_QUALITY_PLANT_MIN to 0.05
            )
        )
        val rcQualityCfg: ImageQualityConfig = snapshot.toImageQualityConfig()
        assertEquals(50.0, rcQualityCfg.blurMin, 0.01)
        assertEquals(0.05, rcQualityCfg.plantMin, 0.001)
    }

    // -------------------------------------------------------------------------
    // 5.2 Trust Score & PII-free Analytics
    // -------------------------------------------------------------------------

    @Test
    fun `trust evaluator tiers and downgrades behave consistently and log without PII`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Baseline tiers
        assertEquals(
            TrustLevel.HIGH,
            DiagnosisTrustEvaluator.evaluateTrust(85, ImageIssue.NONE, emptyList())
        )
        assertEquals(
            TrustLevel.MEDIUM,
            DiagnosisTrustEvaluator.evaluateTrust(70, ImageIssue.NONE, emptyList())
        )
        assertEquals(
            TrustLevel.LOW,
            DiagnosisTrustEvaluator.evaluateTrust(52, ImageIssue.NONE, emptyList())
        )

        // Single downgrade: narrow top-2 candidate gap (<15 points) drops HIGH -> MEDIUM
        val tightCandidate = listOf(CandidateDisease(name = "Brown Spot", confidencePercent = 76))
        val gapAssessment = DiagnosisTrustEvaluator.evaluateTrustDetailed(
            confidencePercent = 85,
            imageIssue = ImageIssue.NONE,
            candidateDiseases = tightCandidate
        )
        assertEquals(TrustLevel.MEDIUM, gapAssessment.trustLevel)
        assertEquals(9, gapAssessment.topCandidateGap)
        assertTrue("narrow_candidate_gap" in gapAssessment.downgradeReasons)

        // Compound downgrades: quality POOR + unlisted disease for crop drops HIGH -> LOW
        val unlistedKnown = DiseaseKnowledgeCatalog.isDiseaseListedForCrop(
            context = context,
            cropType = CropType.RICE,
            diseaseName = "Imaginary Alien Wilt",
            scientificName = "Alienus sp.",
            healthStatus = HealthStatus.SEVERE
        )
        assertFalse(unlistedKnown)
        assertTrue(
            DiseaseKnowledgeCatalog.isDiseaseListedForCrop(
                context = context,
                cropType = CropType.RICE,
                diseaseName = "Rice Blast",
                scientificName = "Pyricularia oryzae",
                healthStatus = HealthStatus.SEVERE
            )
        )

        val multiDowngrade = DiagnosisTrustEvaluator.evaluateTrustDetailed(
            confidencePercent = 86,
            imageIssue = ImageIssue.NONE,
            candidateDiseases = emptyList(),
            qualityStatus = ImageQualityStatus.POOR,
            diseaseKnownForCrop = unlistedKnown
        )
        assertEquals(TrustLevel.LOW, multiDowngrade.trustLevel)
        assertEquals(2, multiDowngrade.downgradeReasons.size)

        // PII-free Analytics trust logging
        val loggedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) {
                loggedEvents += name to params
            }
            override fun setCustomKey(key: String, value: String) = Unit
            override fun recordNonFatal(category: String, throwable: Throwable) = Unit
        })

        AnalyticsEvents.logTrustEvaluated(
            trustLevel = multiDowngrade.trustLevel.wireName,
            confidencePercent = multiDowngrade.confidencePercent,
            candidateGap = multiDowngrade.topCandidateGap,
            qualityStatus = multiDowngrade.qualityStatus.name,
            knownInCatalog = multiDowngrade.diseaseKnownForCrop,
            downgradeCount = multiDowngrade.downgradeReasons.size
        )
        assertEquals(1, loggedEvents.size)
        val (evtName, evtParams) = loggedEvents.first()
        assertEquals(AnalyticsEvents.EVENT_TRUST_EVALUATED, evtName)
        assertEquals("low", evtParams[AnalyticsEvents.PARAM_TRUST_LEVEL])
        assertEquals(2, evtParams[AnalyticsEvents.PARAM_DOWNGRADE_COUNT])
        assertFalse(evtParams.keys.any { it.contains("uid", true) || it.contains("note", true) })
    }

    // -------------------------------------------------------------------------
    // 5.3 PerceptualPhotoHash (64-bit dHash) + Room v10 migration
    // -------------------------------------------------------------------------

    @Test
    fun `dHash detects near-identical photos within hamming distance 6 and Room v9 to v10 preserves scans`() = runBlocking {
        val w = 90
        val h = 80
        // Smooth horizontal/diagonal leaf brightness gradient -> consistent dHash gradients
        val basePixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val g = (50 + (x * 2) + (y / 2)).coerceIn(0, 255)
            Color.rgb(g / 3, g, g / 4)
        }
        val slightlyDarkerPixels = IntArray(w * h) { idx ->
            val c = basePixels[idx]
            val r = ((Color.red(c) - 3).coerceAtLeast(0))
            val g = ((Color.green(c) - 4).coerceAtLeast(0))
            val b = ((Color.blue(c) - 2).coerceAtLeast(0))
            Color.rgb(r, g, b)
        }
        // Inverted gradient produces inverted dHash bits (~64 bit flips)
        val invertedPixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val g = (230 - (x * 2) - (y / 2)).coerceIn(0, 255)
            Color.rgb(g / 3, g, g / 4)
        }

        val hashBase = PerceptualPhotoHash.computeDHashHexFromRgb(basePixels, w, h)
        val hashNear = PerceptualPhotoHash.computeDHashHexFromRgb(slightlyDarkerPixels, w, h)
        val hashOpposite = PerceptualPhotoHash.computeDHashHexFromRgb(invertedPixels, w, h)

        assertEquals(16, hashBase.length)
        assertTrue(PerceptualPhotoHash.hammingDistance(hashBase, hashNear) <= 6)
        assertTrue(PerceptualPhotoHash.isDuplicate(hashBase, hashNear))
        assertFalse(PerceptualPhotoHash.isDuplicate(hashBase, hashOpposite))
        assertTrue(PerceptualPhotoHash.hammingDistance(hashBase, hashOpposite) > 20)

        // Room MIGRATION_9_10 test
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_phase5_migration_9_10.db"
        context.deleteDatabase(dbName)

        val helper = object : SQLiteOpenHelper(context, dbName, null, 9) {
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
                        `planId` TEXT, `followUpCheckpoint` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scans_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `cropType` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `cropVariety` TEXT, `plantOverview` TEXT,
                        `farmerNotes` TEXT, `farmId` TEXT, `farmName` TEXT, `thumbBase64` TEXT,
                        `locationLabel` TEXT, `latitude` REAL, `longitude` REAL, `nearbySummary` TEXT,
                        `nearbyAgroPlacesJson` TEXT NOT NULL, `diseaseName` TEXT NOT NULL,
                        `scientificName` TEXT NOT NULL, `healthStatus` TEXT NOT NULL,
                        `confidencePercent` INTEGER NOT NULL, `summary` TEXT NOT NULL,
                        `symptomsJson` TEXT NOT NULL, `immediateActionsJson` TEXT NOT NULL,
                        `preventionTipsJson` TEXT NOT NULL, `languageCode` TEXT NOT NULL,
                        `treatmentStartedAtEpochMs` INTEGER, `parentScanId` TEXT,
                        `lastFollowUpScanId` TEXT, `recoveryProbability` INTEGER,
                        `imageIssue` TEXT NOT NULL, `trustLevel` TEXT NOT NULL,
                        `candidateDiseasesJson` TEXT NOT NULL, `recommendedProductsJson` TEXT NOT NULL,
                        `feedbackHelpful` INTEGER, `feedbackReason` TEXT, `feedbackAtEpochMs` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        `isPendingEnrichment` INTEGER NOT NULL, `localImagePath` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scans_cache_userId_createdAtEpochMs` ON `scans_cache` (`userId`, `createdAtEpochMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farms_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL,
                        `location` TEXT NOT NULL, `primaryCrop` TEXT NOT NULL, `plotCount` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL, `plantingDateEpochMs` INTEGER,
                        `growthStage` TEXT NOT NULL DEFAULT 'UNKNOWN', `areaValue` REAL,
                        `areaUnit` TEXT, `expectedHarvestDateEpochMs` INTEGER,
                        `weatherAlertsMuted` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farms_cache_userId_createdAtEpochMs` ON `farms_cache` (`userId`, `createdAtEpochMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `disease_guides` (
                        `id` TEXT NOT NULL, `cropType` TEXT NOT NULL, `severity` TEXT NOT NULL,
                        `visualProfile` TEXT NOT NULL, `titleBn` TEXT NOT NULL, `titleEn` TEXT NOT NULL,
                        `scientificName` TEXT NOT NULL, `cropLabelBn` TEXT NOT NULL, `cropLabelEn` TEXT NOT NULL,
                        `symptomsBn` TEXT NOT NULL, `symptomsEn` TEXT NOT NULL, `controlBn` TEXT NOT NULL,
                        `controlEn` TEXT NOT NULL, `possibleCauseBn` TEXT NOT NULL, `possibleCauseEn` TEXT NOT NULL,
                        `preventionBn` TEXT NOT NULL, `preventionEn` TEXT NOT NULL, `subCropKey` TEXT NOT NULL,
                        `subCropLabelBn` TEXT NOT NULL, `subCropLabelEn` TEXT NOT NULL,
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
                        `longitude` REAL, `placesJson` TEXT NOT NULL, `cachedAtEpochMs` INTEGER NOT NULL,
                        `richPlacesJson` TEXT NOT NULL, `isApproximateLocation` INTEGER NOT NULL,
                        `latBucket` TEXT NOT NULL, `lonBucket` TEXT NOT NULL, `radiusMeters` INTEGER NOT NULL,
                        `categoriesKey` TEXT NOT NULL, `cacheKey` TEXT NOT NULL, PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_nearby_agro_cache_userId_cachedAtEpochMs` ON `nearby_agro_cache` (`userId`, `cachedAtEpochMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `treatment_plans` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `scanId` TEXT NOT NULL,
                        `farmId` TEXT, `cropDisplayName` TEXT NOT NULL, `diseaseName` TEXT NOT NULL,
                        `status` TEXT NOT NULL, `stepsJson` TEXT NOT NULL, `followUpDaysCsv` TEXT NOT NULL,
                        `consecutiveWorseCount` INTEGER NOT NULL, `latestRecoveryPercent` INTEGER,
                        `startedAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingCloudSync` INTEGER NOT NULL, `existsOnCloud` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL, PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_plans_userId_scanId` ON `treatment_plans` (`userId`, `scanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_plans_userId_farmId` ON `treatment_plans` (`userId`, `farmId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farm_weather_cache` (
                        `farmId` TEXT NOT NULL, `userId` TEXT NOT NULL, `reportJson` TEXT NOT NULL,
                        `riskLevel` TEXT NOT NULL, `spraySuitable` INTEGER NOT NULL,
                        `fetchedAtEpochMs` INTEGER NOT NULL, `lastAlertedDayKey` TEXT,
                        PRIMARY KEY(`farmId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_weather_cache_userId_farmId` ON `farm_weather_cache` (`userId`, `farmId`)")

                db.execSQL(
                    """
                    INSERT INTO scans_cache VALUES (
                        's9_1', 'uid_9', 'RICE', 'Rice', NULL, NULL, NULL, NULL, NULL, NULL,
                        NULL, NULL, NULL, NULL, '[]', 'Rice Blast', 'Pyricularia oryzae',
                        'MILD', 85, 'Lesions', '[]', '[]', '[]', 'en', NULL, NULL, NULL,
                        75, 'NONE', 'HIGH', '[]', '[]', NULL, NULL, NULL,
                        1700000000000, 1700000000000, 0, NULL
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
            val migrated = roomDb.scanCacheDao().getSnapshot("uid_9")
            assertEquals(1, migrated.size)
            assertNull(migrated.first().photoHash)
            assertNull(migrated.first().qualityStatus)

            val nowMs = 1_800_000_000_000L
            roomDb.scanCacheDao().upsert(
                ScanCacheEntity(
                    id = "s10_recent",
                    userId = "uid_9",
                    cropType = "RICE",
                    cropDisplayName = "Rice",
                    diseaseName = "Rice Blast",
                    scientificName = "Pyricularia oryzae",
                    healthStatus = "MILD",
                    confidencePercent = 88L,
                    summary = "Cached diagnosis",
                    languageCode = "en",
                    createdAtEpochMs = nowMs - 3_600_000L,
                    updatedAtEpochMs = nowMs - 3_600_000L,
                    photoHash = hashBase,
                    qualityStatus = "OK"
                )
            )
            val recent = roomDb.scanCacheDao().getRecentScansWithHash(
                userId = "uid_9",
                cutoffMs = nowMs - PerceptualPhotoHash.DUPLICATE_WINDOW_MS
            )
            assertEquals(1, recent.size)
            assertEquals("s10_recent", recent.first().id)
            assertTrue(PerceptualPhotoHash.isDuplicate(recent.first().photoHash, hashNear))
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    // -------------------------------------------------------------------------
    // 5.4 Treatment Plan Generator
    // -------------------------------------------------------------------------

    @Test
    fun `treatment plan scheduler respects maxApplications reapply interval verbatim dose and PHI hold`() {
        val dayMs = 86_400_000L
        val startMs = 1_750_000_000_000L
        val doseLiteral = "1 ml per 1 L water (max 2 sprays)"
        val product = ApprovedProductEntry(
            id = "test_fungicide",
            cropTypes = listOf(CropType.RICE),
            diseaseKeywords = listOf("blast"),
            productTitleBn = "টেস্ট ছত্রাকনাশক",
            productTitleEn = "Tricyclazole 75WP",
            activeIngredient = "Tricyclazole",
            doseGuide = doseLiteral,
            waitingPeriod = "14 days",
            category = "fungicide",
            verificationRequired = false,
            preHarvestDays = 14,
            maxApplications = 3,
            reapplyIntervalDays = 7,
            protectiveGear = "Gloves & mask"
        )
        val guide = DiseaseGuideEntry(
            id = "rice_blast",
            cropType = CropType.RICE,
            severity = HealthStatus.SEVERE,
            visualProfile = com.example.data.model.VisualSymptomProfile.DARK_SPOTS,
            titleBn = "ধানের ব্লাস্ট",
            titleEn = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "পাতার উপর ডায়মন্ড আকৃতির দাগ",
            symptomsEn = "Diamond-shaped gray-green lesions on leaves",
            controlBn = "অতিরিক্ত ইউরিয়া বন্ধ করুন",
            controlEn = "Drain excess nitrogen standing water",
            immediateActionsEn = listOf("Drain excess nitrogen standing water")
        )

        // Plenty of days until harvest (35 days > 14 + 14) -> all 3 applications scheduled at day 0, 7, 14
        val fullSchedule = TreatmentPlanGenerator.generateProductScheduleSteps(
            catalogEntry = guide,
            approvedProduct = product,
            startDateEpochMs = startMs,
            expectedHarvestDateEpochMs = startMs + 35L * dayMs,
            language = AppLanguage.ENGLISH
        )
        val spraySteps = fullSchedule.filter { it.productId == product.id }
        assertEquals(3, spraySteps.size)
        assertEquals(listOf(0, 7, 14), spraySteps.map { it.dayOffset })
        assertTrue(spraySteps.all { it.title.contains(doseLiteral) })

        // Harvest in 18 days with PHI 14d: day 0 passes (18 - 0 >= 14), day 7 violates (18 - 7 = 11 < 14) -> PHI hold & stop
        val phiConstrained = TreatmentPlanGenerator.generateProductScheduleSteps(
            catalogEntry = null,
            approvedProduct = product,
            startDateEpochMs = startMs,
            expectedHarvestDateEpochMs = startMs + 18L * dayMs,
            language = AppLanguage.ENGLISH
        )
        assertEquals(2, phiConstrained.size)
        assertEquals(0, phiConstrained[0].dayOffset)
        assertTrue(phiConstrained[1].stepId.endsWith("_phi_hold"))
        assertTrue(phiConstrained[1].title.contains("PHI"))
        assertTrue(phiConstrained[1].title.contains("14"))
    }

    // -------------------------------------------------------------------------
    // 5.5 Weather Risk Rules & MET Norway Window
    // -------------------------------------------------------------------------

    @Test
    fun `weather risk rules json scores low moderate and high risk using met norway metrics`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rules = WeatherRiskScorer.loadRules(context)
        assertTrue(rules.size >= 6)

        val url = WeatherRepository.buildMetNorwayUrl(24.851234, 89.379876)
        assertTrue(url.startsWith("https://api.met.no/weatherapi/locationforecast/2.0/compact"))
        assertTrue(url.contains("lat=24.8512"))
        assertTrue(url.contains("lon=89.3799"))

        val riceFarm = FarmRecord(
            id = "f_rice",
            userId = "u1",
            name = "Bogura Rice",
            primaryCrop = CropType.RICE.wireName,
            growthStage = GrowthStage.FLOWERING.wireName
        )

        val dryWindow = listOf(
            DailyWeatherDay("2026-12-10", "clearsky_day", 18.0, 29.0, 0.0, 52, 2.0),
            DailyWeatherDay("2026-12-11", "clearsky_day", 18.0, 29.0, 0.0, 55, 2.2),
            DailyWeatherDay("2026-12-12", "fair_day", 19.0, 30.0, 0.0, 58, 2.4),
            DailyWeatherDay("2026-12-13", "clearsky_day", 18.5, 30.0, 0.0, 54, 1.8)
        )
        val lowReport = WeatherReport(
            locationLabel = "Bogura",
            latitude = 24.85,
            longitude = 89.37,
            temperatureC = 28.0,
            humidityPercent = 56,
            windSpeedMs = 1.7,
            precipitationMm = 0.0,
            symbolCode = "clearsky_day",
            riskLevel = WeatherRiskLevel.LOW,
            spraySuitable = true,
            fetchedAtEpochMs = 1L,
            dailyForecast = dryWindow.drop(2),
            weatherWindow = dryWindow
        )
        val lowAssessment = WeatherRiskScorer.scoreFarmRiskWithRules(lowReport, riceFarm, rules)
        assertTrue("Expected < 40, got ${lowAssessment.score}", lowAssessment.score < 40)
        assertEquals(WeatherRiskLevel.LOW, lowAssessment.riskLevel)

        val moderateWindow = listOf(
            DailyWeatherDay("2026-12-10", "lightrain_day", 22.0, 29.0, 1.6, 74, 3.0),
            DailyWeatherDay("2026-12-11", "partlycloudy_day", 22.0, 29.0, 0.4, 73, 2.5)
        )
        val moderateReport = lowReport.copy(
            temperatureC = 27.0,
            humidityPercent = 76,
            precipitationMm = 0.5,
            symbolCode = "partlycloudy_day",
            dailyForecast = moderateWindow,
            weatherWindow = moderateWindow
        )
        val modAssessment = WeatherRiskScorer.scoreFarmRiskWithRules(moderateReport, riceFarm, rules)
        assertTrue(
            "Expected MODERATE score in 40..69, got ${modAssessment.score}",
            modAssessment.score in 40..69
        )
        assertEquals(WeatherRiskLevel.MODERATE, modAssessment.riskLevel)

        val severeWetWindow = listOf(
            DailyWeatherDay("2026-12-10", "rain", 21.0, 28.0, 7.2, 88, 5.5),
            DailyWeatherDay("2026-12-11", "heavyrain", 22.0, 28.5, 8.0, 90, 6.2),
            DailyWeatherDay("2026-12-12", "rain", 22.0, 27.5, 5.5, 86, 4.8),
            DailyWeatherDay("2026-12-13", "cloudy", 21.0, 28.0, 2.5, 84, 3.5)
        )
        val highReport = lowReport.copy(
            temperatureC = 25.0,
            humidityPercent = 89,
            precipitationMm = 6.0,
            windSpeedMs = 5.5,
            symbolCode = "heavyrain",
            dailyForecast = severeWetWindow.drop(2),
            weatherWindow = severeWetWindow
        )
        val highAssessment = WeatherRiskScorer.scoreFarmRiskWithRules(
            report = highReport,
            farm = riceFarm,
            rules = rules,
            recentSevereCount = 1,
            activeDiseaseHints = listOf("rice blast")
        )
        assertTrue("Expected >= 70, got ${highAssessment.score}", highAssessment.score >= 70)
        assertEquals(WeatherRiskLevel.HIGH, highAssessment.riskLevel)
        assertTrue("rice_blast_window" in highAssessment.matchedRuleIds)
    }

    // -------------------------------------------------------------------------
    // 5.6 Recovery Trend Smoothing & Quality Gating
    // -------------------------------------------------------------------------

    @Test
    fun `recovery timeline smooths via median of 3 and gates trend arrows on quality OK and smoothed delta`() {
        assertEquals(62, RecoveryTimelineAnalyzer.medianOfLastThree(listOf(40, 88, 62)))
        assertEquals(70, RecoveryTimelineAnalyzer.medianOfLastThree(listOf(10, 50, 70, 95)))

        val t0 = Date(1_750_000_000_000L)
        val t1 = Date(1_750_259_200_000L)
        val t2 = Date(1_750_518_400_000L)
        val t3 = Date(1_750_777_600_000L)

        val s0 = ScanRecord(
            id = "s0",
            userId = "u1",
            cropType = "RICE",
            cropDisplayName = "Rice",
            diseaseName = "Blast",
            recoveryProbability = 50,
            imageIssue = ImageIssue.NONE.wireName,
            qualityStatus = "OK",
            createdAt = Timestamp(t0)
        )
        val s1PoorQuality = s0.copy(
            id = "s1",
            parentScanId = "s0",
            recoveryProbability = 75,
            imageIssue = ImageIssue.NONE.wireName,
            qualityStatus = "POOR",
            createdAt = Timestamp(t1)
        )
        val s2GoodJump = s0.copy(
            id = "s2",
            parentScanId = "s1",
            recoveryProbability = 80,
            imageIssue = ImageIssue.NONE.wireName,
            qualityStatus = "OK",
            createdAt = Timestamp(t2)
        )
        val s3HighQualityBigGain = s0.copy(
            id = "s3",
            parentScanId = "s2",
            recoveryProbability = 92,
            imageIssue = ImageIssue.NONE.wireName,
            qualityStatus = "OK",
            createdAt = Timestamp(t3)
        )

        val chain = RecoveryTimelineAnalyzer.buildTimelineChain(s3HighQualityBigGain, listOf(s0, s1PoorQuality, s2GoodJump, s3HighQualityBigGain))
        assertEquals(4, chain.size)

        // s0 -> baseline, no arrow
        assertFalse(chain[0].showTrendArrow)
        assertEquals(50, chain[0].smoothedRecoveryPct)

        // s1 has POOR quality -> arrow suppressed even though delta > 10
        assertEquals(62, chain[1].smoothedRecoveryPct) // median(50, 75) = 62
        assertFalse(chain[1].showTrendArrow)

        // s2 has OK quality, but previous scan (s1) had POOR quality -> arrow suppressed!
        assertEquals(75, chain[2].smoothedRecoveryPct) // median(50, 75, 80) = 75
        assertFalse(chain[2].showTrendArrow)

        // s3 has OK quality AND prev s2 has OK quality: smoothed = median(75, 80, 92) = 80, delta = +5 (< 10) -> suppressed
        assertEquals(80, chain[3].smoothedRecoveryPct)
        assertEquals(5, chain[3].smoothedDeltaRecoveryPct)
        assertFalse(chain[3].showTrendArrow)

        // Clean 2-scan OK jump >= 10 -> arrow shown
        val sFastJump = s0.copy(
            id = "s_fast",
            parentScanId = "s0",
            recoveryProbability = 82,
            qualityStatus = "OK",
            createdAt = Timestamp(t1)
        )
        val fastChain = RecoveryTimelineAnalyzer.buildTimelineChain(sFastJump, listOf(s0, sFastJump))
        assertTrue(fastChain[1].showTrendArrow)
        assertEquals(16, fastChain[1].smoothedDeltaRecoveryPct)

        // "Estimate" / "আনুমানিক" labels exist
        assertEquals("Estimate", stringsFor(AppLanguage.ENGLISH).recoveryEstimateLabel)
        assertEquals("আনুমানিক", stringsFor(AppLanguage.BANGLA).recoveryEstimateLabel)
    }

    // -------------------------------------------------------------------------
    // 5.7 LiteRtCropClassifier, Fallback, & Debug Eval Harness
    // -------------------------------------------------------------------------

    @Test
    fun `litert classifier parses labels calibrates top3 falls back cleanly when tflite absent and runs eval harness`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val labelsJson = context.assets.open("crop_disease_labels.json").bufferedReader().use { it.readText() }
        val config = LiteRtCropClassifier.parseLabelsConfig(labelsJson)
        assertNotNull(config)
        assertTrue(config!!.classes.size >= 30)

        // Temperature scaling narrows logits with low temperature and softens with high temperature
        val logits = FloatArray(config.classes.size) { -2.0f }
        logits[1] = 4.2f // rice_blast
        logits[2] = 2.6f // rice_brown_spot
        logits[0] = 1.1f // healthy_leaf

        val coldProbs = LiteRtCropClassifier.calibratedSoftmax(logits, temperature = 0.8f)
        val warmProbs = LiteRtCropClassifier.calibratedSoftmax(logits, temperature = 2.0f)
        assertEquals(1.0f, coldProbs.sum(), 0.001f)
        assertEquals(1.0f, warmProbs.sum(), 0.001f)
        assertTrue(coldProbs[1] > warmProbs[1])

        val top3 = LiteRtCropClassifier.rankTopKPredictions(
            scores = logits,
            config = config,
            cropFilter = CropType.RICE,
            topK = 3
        )
        assertEquals(3, top3.size)
        assertEquals("rice_blast", top3[0].meta.guideId)
        assertEquals("rice_brown_spot", top3[1].meta.guideId)
        assertTrue(top3[0].confidencePercent >= top3[1].confidencePercent)

        // Without bundled .tflite binary, OfflineCropAnalyzer falls back to HSV heuristic cleanly
        val analyzer = OfflineCropAnalyzer(context)
        try {
            val greenLeaf = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(44, 145, 58))
            }
            val report = analyzer.analyze(greenLeaf, CropType.RICE)
            assertFalse(report.usedMlClassifier)
            assertTrue(report.mlTopPredictions.isEmpty())
            assertTrue(report.looksHealthy)
        } finally {
            analyzer.close()
        }

        // Evaluation harness runs and emits per-class Top-1 and Top-3 accuracy metrics
        val evalReport = OfflineClassifierEvalHarness.runEvaluation(context)
        assertTrue(evalReport.totalSamples >= 4)
        assertTrue(evalReport.perClass.isNotEmpty())
        assertTrue(evalReport.overallTop1Accuracy in 0f..1f)
        assertTrue(evalReport.overallTop3Accuracy >= evalReport.overallTop1Accuracy)
    }

    // -------------------------------------------------------------------------
    // 5.8 Exponential Backoff (0 retries on 4xx except 429)
    // -------------------------------------------------------------------------

    @Test
    fun `exponential backoff retries 429 and 503 but executes 0 retries on 4xx client errors`() = runBlocking {
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = DummyAiClient(),
            remoteConfigProvider = { RemoteConfigSnapshot() },
            appCheckVerifier = { _, _ ->
                com.example.data.firebase.AppCheckTokenStatus(
                    mode = com.example.data.firebase.AppCheckProviderMode.RECAPTCHA,
                    validJwt = true
                )
            },
            authRefresher = { true }
        )

        assertFalse(repo.isTransientFailoverError(IllegalStateException("HTTP 400 Bad Request")))
        assertFalse(repo.isTransientFailoverError(IllegalStateException("HTTP 403 Forbidden")))
        assertFalse(repo.isTransientFailoverError(IllegalStateException("HTTP 404 Not Found")))
        assertTrue(repo.isTransientFailoverError(IllegalStateException("HTTP 429 Too Many Requests")))
        assertTrue(repo.isTransientFailoverError(IllegalStateException("HTTP 503 Service Unavailable")))

        // 400 Bad Request -> strictly 1 attempt (0 retries), 0 recorded delays
        val clientErrDelays = mutableListOf<Long>()
        var clientErrAttempts = 0
        var caught400 = false
        try {
            executeWithExponentialBackoff(
                maxAttempts = 3,
                initialDelayMs = 500L,
                isRetryable = { repo.isTransientFailoverError(it) },
                delayFn = { clientErrDelays += it }
            ) {
                clientErrAttempts++
                throw IllegalStateException("HTTP 400 Bad Request")
            }
        } catch (_: IllegalStateException) {
            caught400 = true
        }
        assertTrue(caught400)
        assertEquals(1, clientErrAttempts)
        assertTrue(clientErrDelays.isEmpty())

        // 429 Rate Limit -> retries with exponential delays (500ms, 1000ms) then succeeds on attempt 3
        val retryDelays = mutableListOf<Long>()
        var rateLimitAttempts = 0
        val result = executeWithExponentialBackoff(
            maxAttempts = 3,
            initialDelayMs = 500L,
            isRetryable = { repo.isTransientFailoverError(it) },
            delayFn = { retryDelays += it }
        ) { attempt ->
            rateLimitAttempts++
            if (attempt < 3) throw IllegalStateException("HTTP 429 Too Many Requests")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(3, rateLimitAttempts)
        assertEquals(listOf(500L, 1000L), retryDelays)
    }
}
