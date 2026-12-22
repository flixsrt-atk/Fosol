package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.location.LocationPrivacy
import com.example.data.model.CandidateDisease
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.offline.AiProductRecommendationInput
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.ApprovedProductEntry
import com.example.data.offline.DiagnosisTrustEvaluator
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.theme.HealthyCroppingTheme
import kotlin.math.abs
import kotlinx.coroutines.test.runTest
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
@Config(sdk = [36])
class Phase1GroundingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `location privacy coarsens coordinates onto 5km grid before cloud upload`() {
        val exactLat = 24.847312
        val exactLon = 89.371245
        val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(exactLat, exactLon)

        requireNotNull(coarseLat)
        requireNotNull(coarseLon)
        assertTrue(abs(coarseLat - exactLat) <= 0.025)
        assertTrue(abs(coarseLon - exactLon) <= 0.025)
        // Exact precision should be strictly stripped onto the 0.045 degree step grid
        assertTrue(abs(coarseLat - exactLat) > 0.0001 || abs(coarseLon - exactLon) > 0.0001)

        val (nullLat, nullLon) = LocationPrivacy.coarsenLatLon(null, null)
        assertNull(nullLat)
        assertNull(nullLon)

        val scan = ScanRecord(
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            diseaseName = "ধানের ব্লাস্ট",
            summary = "Test summary",
            latitude = exactLat,
            longitude = exactLon,
            imageIssue = ImageIssue.NONE.wireName,
            trustLevel = TrustLevel.HIGH.wireName
        )
        val payload = scan.toCreateMap("user_123")
        assertEquals(coarseLat, payload["latitude"])
        assertEquals(coarseLon, payload["longitude"])
        assertEquals("NONE", payload["imageIssue"])
        assertEquals("HIGH", payload["trustLevel"])
        assertFalse(payload.containsKey("candidateDiseases"))
        assertFalse(payload.containsKey("recommendedProducts"))

        val aiCoarse = LocationPrivacy.formatCoarseLocationForAi("Bogura Sadar", exactLat, exactLon)
        assertTrue(aiCoarse.contains("Bogura Sadar"))
        assertTrue(aiCoarse.contains("24.85"))
        assertTrue(aiCoarse.contains("89.37"))
        assertFalse(aiCoarse.contains("24.8473"))
    }

    @Test
    fun `approved product catalog excludes unverified todo entries drops unapproved ids and grounds disease knowledge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawLoaded = ApprovedProductCatalog.loadProducts(context)
        assertTrue(rawLoaded.isNotEmpty())
        val verifiedLoaded = ApprovedProductCatalog.loadVerifiedProducts(context)
        // Bundled asset currently has verificationRequired=true / TODO entries, which must never be exposed
        assertTrue(verifiedLoaded.isEmpty())

        val verifiedEntry = ApprovedProductEntry(
            id = "verified_rice_fungicide_guide",
            cropTypes = listOf(CropType.RICE),
            diseaseKeywords = listOf("blast", "fungicide", "pyricularia"),
            productTitleBn = "ধানের ব্লাস্ট অনুমোদিত ছত্রাকনাশক",
            productTitleEn = "Rice Blast Fungicide Guide",
            activeIngredient = "Tricyclazole 75% WP",
            doseGuide = "0.6 g/L water",
            waitingPeriod = "14 days",
            category = "fungicide",
            verificationRequired = false,
            preHarvestDays = 14,
            protectiveGear = "Gloves and mask",
            source = "DAE Guideline"
        )
        val unverifiedTodoEntry = verifiedEntry.copy(
            id = "dae_todo_rice_fungal",
            productTitleEn = "TODO: Unverified guide",
            verificationRequired = true
        )

        val validated = ApprovedProductCatalog.validateAndResolveProductsFromEntries(
            entries = listOf(verifiedEntry, unverifiedTodoEntry),
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            aiRecommendedProducts = listOf(
                AiProductRecommendationInput(id = "unapproved_fake_brand_x99", doseNote = "99ml/L"),
                AiProductRecommendationInput(id = "dae_todo_rice_fungal"),
                AiProductRecommendationInput(id = verifiedEntry.id)
            ),
            healthStatus = HealthStatus.MILD,
            imageIssue = ImageIssue.NONE,
            language = AppLanguage.ENGLISH
        )
        assertEquals(listOf(verifiedEntry.id), validated.map { it.id })

        // Unknown-only AI products yield empty list (allowing officer / 16123 fallback banner)
        val noneValid = ApprovedProductCatalog.validateAndResolveProductsFromEntries(
            entries = listOf(verifiedEntry),
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            aiRecommendedProducts = listOf(AiProductRecommendationInput(id = "illegal_brand_123")),
            healthStatus = HealthStatus.SEVERE,
            imageIssue = ImageIssue.NONE,
            language = AppLanguage.ENGLISH
        )
        assertTrue(noneValid.isEmpty())

        val topMatches = DiseaseKnowledgeCatalog.findTopMatches(
            context = context,
            cropType = CropType.RICE,
            farmerNotes = "diamond leaf spots with gray center on paddy",
            maxEntries = 3
        )
        assertTrue(topMatches.size in 1..3)
        assertTrue(topMatches.all { it.cropType == CropType.RICE })

        val matched = ApprovedProductCatalog.matchProductsFromEntries(
            entries = listOf(verifiedEntry, unverifiedTodoEntry),
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            aiSuggestedQueries = listOf("unapproved_fake_brand_x99", "fungicide", "blast"),
            language = AppLanguage.ENGLISH
        )
        assertTrue(matched.isNotEmpty())
        assertTrue(matched.none { it.title.contains("unapproved_fake_brand_x99", ignoreCase = true) })
        assertTrue(matched.none { it.verificationRequired })
        assertTrue(matched.none { it.activeIngredient.contains("TODO", ignoreCase = true) })
    }

    @Test
    fun `diagnosis trust evaluator classifies high medium low and retake tiers`() {
        assertEquals(
            TrustLevel.RETAKE_REQUIRED,
            DiagnosisTrustEvaluator.evaluateTrust(
                confidencePercent = 90,
                imageIssue = ImageIssue.TOO_BLURRY,
                candidateDiseases = emptyList()
            )
        )
        assertEquals(
            TrustLevel.LOW,
            DiagnosisTrustEvaluator.evaluateTrust(
                confidencePercent = 35,
                imageIssue = ImageIssue.NONE,
                candidateDiseases = emptyList()
            )
        )
        // Small gap vs top alternative downgrades high confidence to MEDIUM
        assertEquals(
            TrustLevel.MEDIUM,
            DiagnosisTrustEvaluator.evaluateTrust(
                confidencePercent = 82,
                imageIssue = ImageIssue.NONE,
                candidateDiseases = listOf(CandidateDisease(name = "Brown Spot", confidencePercent = 72))
            )
        )
        assertEquals(
            TrustLevel.HIGH,
            DiagnosisTrustEvaluator.evaluateTrust(
                confidencePercent = 88,
                imageIssue = ImageIssue.NONE,
                candidateDiseases = listOf(CandidateDisease(name = "Brown Spot", confidencePercent = 50))
            )
        )
    }

    @Test
    fun `room migration 4 to 5 preserves existing v4 scans and sets grounded defaults`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "phase1_migration_4_5_test.db"
        context.deleteDatabase(dbName)

        // Seed an exact Room v4 database file
        val helper = object : SQLiteOpenHelper(context, dbName, null, 4) {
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
                        'legacy_scan_v4', 'farmer_1', 'RICE', 'ধান', '[]',
                        'ধানের ব্লাস্ট', 'Pyricularia oryzae', 'MILD', 84,
                        'Legacy v4 summary preserved across migration.', '[]', '[]', '[]',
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
            val migratedScans = roomDb.scanCacheDao().getSnapshot("farmer_1")
            assertEquals(1, migratedScans.size)
            val entity = migratedScans.first()
            assertEquals("legacy_scan_v4", entity.id)
            assertEquals("ধানের ব্লাস্ট", entity.diseaseName)
            assertEquals("Legacy v4 summary preserved across migration.", entity.summary)
            assertEquals("NONE", entity.imageIssue)
            assertEquals("MEDIUM", entity.trustLevel)
            assertEquals("[]", entity.candidateDiseasesJson)
            assertEquals("[]", entity.recommendedProductsJson)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `diagnosis detail UI renders retake card trust badge candidate diseases and whitelisted products`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var retakeClicked = false
        val scan = ScanRecord(
            id = "scan_grounded_ui",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            healthStatus = "MILD",
            confidencePercent = 58,
            summary = "Possible blast lesions visible, though photo is slightly blurry.",
            immediateActions = listOf("Inspect leaf margins in daylight"),
            imageIssue = ImageIssue.TOO_BLURRY.wireName,
            trustLevel = TrustLevel.RETAKE_REQUIRED.wireName,
            candidateDiseases = listOf(
                CandidateDisease(
                    name = "Brown Spot",
                    scientificName = "Bipolaris oryzae",
                    confidencePercent = 44,
                    distinguishingHint = "Oval uniform brown lesions without gray center"
                ).toWireString()
            ),
            recommendedProducts = listOf(
                RecommendedProduct(
                    id = "verified_rice_fungal",
                    title = "Rice Blast Management Guide",
                    activeIngredient = "Tricyclazole 75% WP",
                    doseGuide = "0.6 g/L water",
                    waitingPeriod = "14 days",
                    category = "fungicide",
                    verificationRequired = false
                ).toWireString()
            )
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onRetakePhotoClick = { retakeClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("retake_photo_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("retake_photo_action_button").performClick()
        assertTrue(retakeClicked)

        composeRule.onNodeWithTag("diagnosis_trust_level_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("candidate_diseases_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.candidateDiseasesLowTrustTitle).assertIsDisplayed()
        // Low-trust candidates start collapsed and expand on toggle tap
        composeRule.onNodeWithText("Brown Spot", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("candidate_diseases_toggle").performScrollTo().performClick()
        composeRule.onNodeWithText("Brown Spot", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("recommended_products_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rice Blast Management Guide").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_safety_line").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `severe scan with empty allowlist products renders consult DAE officer callout`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val severeScan = ScanRecord(
            id = "scan_severe_no_products",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Severe Bacterial Leaf Blight",
            healthStatus = "SEVERE",
            confidencePercent = 85,
            summary = "Rapidly spreading blight streaks.",
            immediateActions = listOf("Drain standing field water"),
            imageIssue = ImageIssue.NONE.wireName,
            trustLevel = TrustLevel.HIGH.wireName,
            recommendedProducts = emptyList()
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = severeScan,
                        strings = strings,
                        language = AppLanguage.ENGLISH
                    )
                }
            }
        }

        composeRule.onNodeWithTag("diagnosis_consult_officer_callout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.resultSafetyLine).performScrollTo().assertIsDisplayed()
    }
}
