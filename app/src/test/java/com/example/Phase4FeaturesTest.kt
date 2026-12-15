package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage
import com.example.data.model.HealthStatus
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlanStatus
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.CaptureQualityHint
import com.example.data.offline.PhotoQualityGate
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.RecoveryTrend
import com.example.data.offline.TreatmentPlanGenerator
import com.example.data.repository.ReminderRepository
import com.example.data.repository.TreatmentPlanRepository
import com.example.data.units.AreaUnit
import com.example.data.units.DoseDisplayMode
import com.example.data.units.LocalUnitSettings
import com.example.data.units.LocalUnitsConverter
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.data.weather.WeatherRiskScorer
import com.example.i18n.AppLanguage
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class Phase4FeaturesTest {

    @Test
    fun `local units converter handles bangladesh area conversions and tank scaling only for verified doses`() {
        val shotokInOneBigha = LocalUnitsConverter.convertArea(
            value = 1.0,
            fromUnit = AreaUnit.BIGHA,
            toUnit = AreaUnit.SHOTOK
        )
        assertEquals(33.057, shotokInOneBigha, 0.2)

        val formattedArea = LocalUnitsConverter.formatArea(
            value = 2.0,
            storedUnit = AreaUnit.SHOTOK,
            displaySettings = LocalUnitSettings(areaUnit = AreaUnit.SHOTOK),
            language = AppLanguage.ENGLISH
        )
        assertEquals("2 Shotok", formattedArea)

        val verified = RecommendedProduct(
            id = "azoxystrobin_propiconazole",
            title = "Verified Fungicide",
            activeIngredient = "Azoxystrobin + Propiconazole",
            doseGuide = "1.5 ml / liter",
            waitingPeriod = "14 days",
            verificationRequired = false,
            preHarvestDays = 14
        )
        val tankDoseEn = LocalUnitsConverter.formatVerifiedProductDose(
            product = verified,
            settings = LocalUnitSettings(
                doseDisplayMode = DoseDisplayMode.PER_TANK,
                sprayerTankLiters = 16.0
            ),
            language = AppLanguage.ENGLISH
        )
        assertTrue(tankDoseEn.contains("24 ml"))
        assertTrue(tankDoseEn.contains("16L"))

        val unverifiedTodo = RecommendedProduct(
            id = "custom",
            title = "Unknown",
            activeIngredient = "TODO",
            doseGuide = "TODO: Verify label dose",
            waitingPeriod = "TODO"
        )
        assertEquals(
            "TODO: Verify label dose",
            LocalUnitsConverter.formatVerifiedProductDose(
                product = unverifiedTodo,
                settings = LocalUnitSettings(doseDisplayMode = DoseDisplayMode.PER_TANK),
                language = AppLanguage.ENGLISH
            )
        )
    }

    @Test
    fun `photo quality gate detects dark flat low-detail and sharp textured frames`() {
        val w = 64
        val h = 64

        val darkFrame = ByteArray(w * h) { 18.toByte() }
        val darkResult = PhotoQualityGate.assessYPlane(darkFrame, w, h, w)
        assertEquals(CaptureQualityHint.MORE_LIGHT, darkResult.hint)
        assertFalse(darkResult.isAcceptable)

        val flatBrightFrame = ByteArray(w * h) { 170.toByte() }
        val flatResult = PhotoQualityGate.assessYPlane(flatBrightFrame, w, h, w)
        assertEquals(CaptureQualityHint.HOLD_STEADY, flatResult.hint)
        assertFalse(flatResult.isAcceptable)

        val smoothGradientFrame = ByteArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            (90 + ((x + y) % 16) * 4).coerceAtMost(240).toByte()
        }
        val gradientResult = PhotoQualityGate.assessYPlane(smoothGradientFrame, w, h, w)
        assertNotNull(gradientResult.hint)

        val sharpFrame = ByteArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (((x / 2) + (y / 2)) % 2 == 0) 60.toByte() else 210.toByte()
        }
        val sharpResult = PhotoQualityGate.assessYPlane(sharpFrame, w, h, w)
        assertEquals(CaptureQualityHint.READY, sharpResult.hint)
        assertTrue(sharpResult.isAcceptable)
    }

    @Test
    fun `treatment plan generator and repository create step reminders toggle completion and track double worse escalation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val db = Room.inMemoryDatabaseBuilder(context, HealthyCroppingDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val reminderRepo = ReminderRepository(
                context = context,
                isOnlineProvider = { false },
                dao = db.careReminderDao()
            )
            val planRepo = TreatmentPlanRepository(
                context = context,
                isOnlineProvider = { false },
                dao = db.treatmentPlanDao(),
                reminderRepository = reminderRepo
            )

            val scan = ScanRecord(
                id = "scan_blast_p4",
                userId = "farmer_p4",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                farmId = "farm_p4",
                diseaseName = "Rice Blast",
                scientificName = "Pyricularia oryzae",
                healthStatus = HealthStatus.SEVERE.wireName,
                confidencePercent = 89,
                recoveryProbability = 72,
                immediateActions = listOf("Stop top-dress urea", "Maintain 3-5 cm standing water")
            )

            val created = planRepo.startTreatmentPlan(
                userId = "farmer_p4",
                scan = scan,
                language = AppLanguage.ENGLISH,
                followUpDays = listOf(3, 7)
            ).getOrThrow()

            val steps = created.parsedSteps()
            assertTrue(steps.any { !it.isFollowUp && it.title.contains("Stop top-dress urea") })
            assertEquals(listOf(3, 7), steps.filter { it.isFollowUp }.map { it.dayOffset })

            val reminders = db.careReminderDao().observeAllForUser("farmer_p4").first()
            assertEquals(steps.size, reminders.size)
            assertEquals(2, reminders.count { it.followUpCheckpoint })
            assertTrue(reminders.all { it.planId == created.id })

            // Record two consecutive WORSE follow-up outcomes -> triggers officer escalation threshold (>= 2)
            val worseOnce = planRepo.recordFollowUpOutcome(
                userId = "farmer_p4",
                parentScanId = scan.id,
                trend = RecoveryTrend.WORSE,
                newRecoveryPercent = 58
            ).getOrThrow()!!
            assertEquals(1L, worseOnce.consecutiveWorseCount)
            assertEquals(TreatmentPlanStatus.WORSE, worseOnce.statusEnum())

            val worseTwice = planRepo.recordFollowUpOutcome(
                userId = "farmer_p4",
                parentScanId = scan.id,
                trend = RecoveryTrend.WORSE,
                newRecoveryPercent = 40
            ).getOrThrow()!!
            assertEquals(2L, worseTwice.consecutiveWorseCount)

            // Toggle all steps done -> status becomes COMPLETED
            var latestPlan = worseTwice
            for (step in latestPlan.parsedSteps()) {
                latestPlan = planRepo.toggleStepDone("farmer_p4", latestPlan.id, step.stepId).getOrThrow()
            }
            assertEquals(TreatmentPlanStatus.COMPLETED, latestPlan.statusEnum())
        } finally {
            db.close()
        }
    }

    @Test
    fun `weather risk scorer differentiates conducive high-risk conditions from low-risk dry spray windows`() {
        val riceFloweringFarm = FarmRecord(
            id = "farm_rice",
            userId = "u1",
            name = "Boro Plot",
            primaryCrop = CropType.RICE.wireName,
            growthStage = GrowthStage.FLOWERING.wireName
        )

        val highRiskReport = WeatherReport(
            locationLabel = "Bogura",
            latitude = 24.85,
            longitude = 89.37,
            temperatureC = 25.5,
            apparentTemperatureC = 27.0,
            humidityPercent = 88,
            windSpeedKmh = 14.0,
            precipitationMm = 4.2,
            rainProbPercent = 75,
            weatherCode = 61,
            riskLevel = WeatherRiskLevel.LOW,
            spraySuitable = true,
            fetchedAtEpochMs = 1_700_000_000_000L
        )
        val (highRisk, highSprayOk) = WeatherRiskScorer.scoreFarmRisk(
            report = highRiskReport,
            farm = riceFloweringFarm,
            recentSevereCount = 1,
            openPlansCount = 1
        )
        assertEquals(WeatherRiskLevel.HIGH, highRisk)
        assertFalse(highSprayOk)

        val lowRiskReport = highRiskReport.copy(
            temperatureC = 26.0,
            humidityPercent = 48,
            windSpeedKmh = 6.0,
            precipitationMm = 0.0,
            rainProbPercent = 5
        )
        val (lowRisk, lowSprayOk) = WeatherRiskScorer.scoreFarmRisk(
            report = lowRiskReport,
            farm = riceFloweringFarm,
            recentSevereCount = 0,
            openPlansCount = 0
        )
        assertEquals(WeatherRiskLevel.LOW, lowRisk)
        assertTrue(lowSprayOk)
    }

    @Test
    fun `recovery timeline analyzer builds ordered chain and detects pre-harvest PHI conflict`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val products = ApprovedProductCatalog.loadProducts(context)
        assertTrue(products.isNotEmpty())

        val nowMs = 1_720_000_000_000L
        val root = ScanRecord(
            id = "scan_root",
            farmId = "farm_phi",
            cropType = CropType.RICE.wireName,
            healthStatus = HealthStatus.SEVERE.wireName,
            recoveryProbability = 55,
            recommendedProducts = listOf("dae_todo_rice_fungal|Fungicide|TODO|14 days|TODO|fungicide|true"),
            createdAt = Timestamp(Date(nowMs - 6 * 86_400_000L))
        )
        val follow1 = ScanRecord(
            id = "scan_f1",
            parentScanId = "scan_root",
            farmId = "farm_phi",
            cropType = CropType.RICE.wireName,
            healthStatus = HealthStatus.MILD.wireName,
            recoveryProbability = 74,
            createdAt = Timestamp(Date(nowMs - 3 * 86_400_000L))
        )
        val follow2 = ScanRecord(
            id = "scan_f2",
            parentScanId = "scan_f1",
            farmId = "farm_phi",
            cropType = CropType.RICE.wireName,
            healthStatus = HealthStatus.SEVERE.wireName,
            recoveryProbability = 52,
            createdAt = Timestamp(Date(nowMs))
        )

        val chain = RecoveryTimelineAnalyzer.buildTimelineChain(
            anchorScan = follow2,
            allScans = listOf(follow2, root, follow1)
        )
        assertEquals(listOf("scan_root", "scan_f1", "scan_f2"), chain.map { it.scan.id })
        assertEquals(RecoveryTrend.BASELINE, chain[0].trendVsPrevious)
        assertEquals(RecoveryTrend.IMPROVING, chain[1].trendVsPrevious)
        assertEquals(19, chain[1].deltaRecoveryPct)
        assertEquals(RecoveryTrend.WORSE, chain[2].trendVsPrevious)

        val farmSoonHarvest = FarmRecord(
            id = "farm_phi",
            name = "East Boro Plot",
            expectedHarvestDateEpochMs = nowMs + (5L * 86_400_000L)
        )
        val activePlan = TreatmentPlanGenerator.generatePlan(
            context = context,
            scan = root,
            userId = "u1",
            language = AppLanguage.ENGLISH,
            nowMs = nowMs
        ).copy(id = "plan_phi")

        val conflict = RecoveryTimelineAnalyzer.findPreHarvestConflict(
            farm = farmSoonHarvest,
            activePlans = listOf(activePlan),
            allScans = listOf(root, follow1, follow2),
            productsCatalog = products,
            nowMs = nowMs
        )
        assertNotNull(conflict)
        assertEquals(14, conflict!!.maxPreHarvestDays)
        assertEquals(5, conflict.daysUntilHarvest)
    }

    @Test
    fun `room migration 8 to 9 preserves existing farms and reminders and initializes weather and plan tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_phase4_migration_8_9.db"
        context.deleteDatabase(dbName)

        val helper = object : SQLiteOpenHelper(context, dbName, null, 8) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farms_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL,
                        `location` TEXT NOT NULL, `primaryCrop` TEXT NOT NULL, `plotCount` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farms_cache_userId_createdAtEpochMs` ON `farms_cache` (`userId`, `createdAtEpochMs`)")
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
                    "INSERT INTO farms_cache VALUES ('f8_1', 'uid_8', 'North Field', 'Bogura', 'RICE', 2, 'Legacy note', 1700000000000, 1700000000000)"
                )
                db.execSQL(
                    "INSERT INTO care_reminders VALUES ('r8_1', 'uid_8', 's8_1', 'Rice', 'Blast', NULL, 1710000000000, 'ONCE', NULL, 'Spray', 'PENDING', NULL, 1700000000000, 0, 1, 0)"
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
            val farms = roomDb.farmCacheDao().getSnapshot("uid_8")
            assertEquals(1, farms.size)
            assertEquals("UNKNOWN", farms.first().growthStage)
            assertFalse(farms.first().weatherAlertsMuted)
            assertNull(farms.first().areaValue)

            val reminder = roomDb.careReminderDao().getById("r8_1")
            assertNotNull(reminder)
            assertNull(reminder!!.planId)
            assertFalse(reminder.followUpCheckpoint)

            assertEquals(0, roomDb.treatmentPlanDao().getAllSnapshot("uid_8").size)
            assertNull(roomDb.farmWeatherCacheDao().getByFarmId("f8_1"))
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
