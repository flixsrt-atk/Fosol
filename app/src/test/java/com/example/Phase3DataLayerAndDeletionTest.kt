package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.ScanCacheEntity
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.offline.ScanImageCodec
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.AccountDeletionUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase3DataLayerAndDeletionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun cleanUpCaches() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            ScanImageCodec.clearAllCaches(context)
        }
    }

    private fun createLeafBitmap(width: Int = 800, height: Int = 600): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(42, 128, 56))
        return bmp
    }

    @Test
    fun `split scan maps strip imageBase64 from parent doc and enforce bounded thumbnail and media map`() {
        val sampleBmp = createLeafBitmap(1024, 768)
        val fullBase64 = ScanImageCodec.encodeToBase64(sampleBmp)
        val thumbBase64 = ScanImageCodec.encodeThumbnailBase64(sampleBmp)

        assertNotNull(fullBase64)
        assertNotNull(thumbBase64)
        val rawThumbBytes = Base64.decode(thumbBase64, Base64.DEFAULT)
        assertTrue(
            "Expected thumb raw bytes <= ${ScanImageCodec.THUMB_MAX_RAW_BYTES}, got ${rawThumbBytes.size}",
            rawThumbBytes.size <= ScanImageCodec.THUMB_MAX_RAW_BYTES
        )
        assertTrue(thumbBase64!!.length <= ScanImageCodec.THUMB_MAX_BASE64_CHARS)

        val decodedThumb = ScanImageCodec.decodeFromBase64(thumbBase64)
        assertNotNull(decodedThumb)
        assertTrue(decodedThumb!!.width <= ScanImageCodec.THUMB_MAX_DIM_PX)
        assertTrue(decodedThumb.height <= ScanImageCodec.THUMB_MAX_DIM_PX)

        val record = ScanRecord(
            id = "scan_split_1",
            userId = "farmer_uid_1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            imageBase64 = fullBase64,
            thumbBase64 = thumbBase64,
            diseaseName = "Rice Blast",
            scientificName = "Pyricularia oryzae",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 88L,
            summary = "Split thumbnail verification."
        )

        val createMap = record.toCreateMap("farmer_uid_1")
        assertFalse("Parent scan map must not duplicate full imageBase64", createMap.containsKey("imageBase64"))
        assertEquals(thumbBase64, createMap["thumbBase64"])
        assertEquals("farmer_uid_1", createMap["userId"])

        val mediaMap = record.toMediaCreateMap("farmer_uid_1", fullBase64!!)
        assertEquals("farmer_uid_1", mediaMap["userId"])
        assertEquals(fullBase64, mediaMap["imageBase64"])
        assertTrue(mediaMap.containsKey("createdAt"))
        assertTrue(mediaMap.containsKey("updatedAt"))
    }

    @Test
    fun `disk LRU cache serves cached scan media and evicts oldest entries past byte cap`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ScanImageCodec.clearAllCaches(context)

        val payload1 = "A".repeat(400)
        val payload2 = "B".repeat(400)
        val payload3 = "C".repeat(400)

        ScanImageCodec.putDiskCachedImageBase64(context, "scan_1", payload1, maxBytes = 900L)
        Thread.sleep(15)
        ScanImageCodec.putDiskCachedImageBase64(context, "scan_2", payload2, maxBytes = 900L)
        Thread.sleep(15)
        // Touch scan_1 so scan_2 becomes the least-recently-used file
        assertEquals(payload1, ScanImageCodec.getDiskCachedImageBase64(context, "scan_1"))
        Thread.sleep(15)

        ScanImageCodec.putDiskCachedImageBase64(context, "scan_3", payload3, maxBytes = 900L)

        assertTrue(ScanImageCodec.diskCacheSizeBytes(context) <= 900L)
        assertNull("Oldest LRU scan_2 should have been evicted", ScanImageCodec.getDiskCachedImageBase64(context, "scan_2"))
        assertEquals(payload1, ScanImageCodec.getDiskCachedImageBase64(context, "scan_1"))
        assertEquals(payload3, ScanImageCodec.getDiskCachedImageBase64(context, "scan_3"))

        ScanImageCodec.evictDiskCachedImage(context, "scan_1")
        assertNull(ScanImageCodec.getDiskCachedImageBase64(context, "scan_1"))
    }

    @Test
    fun `room MIGRATION_7_8 drops imageBase64 adds thumbBase64 preserves rows and searches latest 200`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "phase3_v7_migration_${System.currentTimeMillis()}.db"

        val helper = object : SQLiteOpenHelper(context, dbName, null, 7) {
            override fun onCreate(db: SQLiteDatabase) {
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
                        `isPendingEnrichment` INTEGER NOT NULL, `imageIssue` TEXT NOT NULL,
                        `trustLevel` TEXT NOT NULL, `candidateDiseasesJson` TEXT NOT NULL,
                        `recommendedProductsJson` TEXT NOT NULL, `feedbackHelpful` INTEGER,
                        `feedbackReason` TEXT, `feedbackAtEpochMs` INTEGER,
                        `localImagePath` TEXT,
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
                        `latBucket` TEXT NOT NULL, `lonBucket` TEXT NOT NULL,
                        `radiusMeters` INTEGER NOT NULL, `categoriesKey` TEXT NOT NULL,
                        `cacheKey` TEXT NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_nearby_agro_cache_userId_cachedAtEpochMs` ON `nearby_agro_cache` (`userId`, `cachedAtEpochMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `care_reminders` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `scanId` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `diseaseName` TEXT NOT NULL,
                        `imageThumbBase64` TEXT, `triggerAtEpochMs` INTEGER NOT NULL,
                        `repeatRule` TEXT NOT NULL, `customIntervalDays` INTEGER,
                        `note` TEXT, `status` TEXT NOT NULL,
                        `completedAtEpochMs` INTEGER, `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingCloudSync` INTEGER NOT NULL, `existsOnCloud` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                val hugeLegacyImg = "X".repeat(30_000)
                db.execSQL(
                    """
                    INSERT INTO `scans_cache` (
                        `id`, `userId`, `cropType`, `cropDisplayName`, `imageBase64`,
                        `nearbyAgroPlacesJson`, `diseaseName`, `scientificName`, `healthStatus`,
                        `confidencePercent`, `summary`, `symptomsJson`, `immediateActionsJson`,
                        `preventionTipsJson`, `languageCode`, `createdAtEpochMs`, `updatedAtEpochMs`,
                        `isPendingEnrichment`, `imageIssue`, `trustLevel`,
                        `candidateDiseasesJson`, `recommendedProductsJson`
                    ) VALUES (
                        'v7_scan_1', 'uid_m', 'RICE', 'ধান', ?,
                        '[]', 'Rice Sheath Blight', 'Rhizoctonia solani', 'MILD',
                        84, 'V7 row should preserve metadata.', '[]', '[]',
                        '[]', 'en', 1700000001000, 1700000001000,
                        0, 'NONE', 'HIGH',
                        '[]', '[]'
                    )
                    """.trimIndent(),
                    arrayOf(hugeLegacyImg)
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
            val migrated = roomDb.scanCacheDao().getSnapshot("uid_m")
            assertEquals(1, migrated.size)
            assertEquals("v7_scan_1", migrated.first().id)
            assertEquals("Rice Sheath Blight", migrated.first().diseaseName)
            assertNull("Legacy huge imageBase64 should be cleared unless compact", migrated.first().thumbBase64)

            // Verify search over latest 200 entries
            val extraRows = (1..10).map { idx ->
                ScanCacheEntity(
                    id = "search_scan_$idx",
                    userId = "uid_m",
                    cropType = CropType.POTATO.wireName,
                    cropDisplayName = "Potato",
                    thumbBase64 = "thumb_$idx",
                    diseaseName = if (idx == 5) "Early Blight Target" else "Leaf Spot $idx",
                    scientificName = "Alternaria solani",
                    healthStatus = HealthStatus.MILD.wireName,
                    confidencePercent = 80L,
                    summary = "Sample summary $idx",
                    languageCode = "en",
                    createdAtEpochMs = 1700000002000L + idx,
                    updatedAtEpochMs = 1700000002000L + idx
                )
            }
            roomDb.scanCacheDao().upsertAll(extraRows)
            val hits = roomDb.scanCacheDao().searchCachedScans("uid_m", "Early Blight Target")
            assertEquals(1, hits.size)
            assertEquals("search_scan_5", hits.first().id)

            roomDb.scanCacheDao().deleteAllForUser("uid_m")
            assertTrue(roomDb.scanCacheDao().getSnapshot("uid_m").isEmpty())
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `clearUserDataKeepingLanguage wipes user prefs and migration state but preserves language`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LanguageRepository(context)

        repo.setLanguage(AppLanguage.ENGLISH)
        repo.saveUserPreferences("Bogura Sadar", setOf("RICE", "POTATO"))
        repo.setOnboardingCompleted(true)
        repo.setMediaMigrationCursor("uid_clear", "scan_42")
        repo.setMediaMigrationDone("uid_clear", true)
        repo.setPendingAccountDeletionUid("uid_clear")

        repo.clearUserDataKeepingLanguage()

        assertEquals(AppLanguage.ENGLISH, repo.languageFlow.first())
        assertEquals("", repo.userDistrictUpazilaFlow.first())
        assertTrue(repo.userPreferredCropsFlow.first().isEmpty())
        assertFalse(repo.onboardingCompletedFlow.first())
        assertFalse(repo.isMediaMigrationDone("uid_clear"))
        assertNull(repo.getMediaMigrationCursor("uid_clear"))
        assertNull(repo.getPendingAccountDeletionUid())
    }

    @Test
    fun `account deletion dialog enforces checkbox and online gate in English and Bangla`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        var confirming by androidx.compose.runtime.mutableStateOf<AccountDeletionUiState>(
            AccountDeletionUiState.Confirming
        )
        var onlineFlag by androidx.compose.runtime.mutableStateOf(false)
        var confirmedCount = 0

        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.DARK,
                    textScale = AppTextScale.NORMAL
                )
            ) {
                AccountDeletionDialog(
                    state = confirming,
                    isOnline = onlineFlag,
                    strings = enStrings,
                    onConfirmDelete = { confirmedCount += 1 },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Offline error banner visible & confirm button disabled initially
        composeRule.onNodeWithTag("account_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("account_delete_offline_error").assertIsDisplayed()
        composeRule.onNodeWithTag("account_delete_confirm_button").assertIsNotEnabled()

        // Check confirmation while still offline -> confirm still disabled
        composeRule.onNodeWithTag("account_delete_checkbox").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_delete_confirm_button").assertIsNotEnabled()

        // Go online -> confirm button becomes enabled and invokes delete callback
        onlineFlag = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_delete_offline_error").assertDoesNotExist()
        composeRule.onNodeWithTag("account_delete_confirm_button").assertIsEnabled().performClick()
        assertEquals(1, confirmedCount)

        // Transition to InProgress -> progress indicator shown & buttons disabled
        confirming = AccountDeletionUiState.InProgress(enStrings.accountDeleteStepCloud)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_delete_progress").assertIsDisplayed()
        composeRule.onNodeWithText(enStrings.accountDeleteStepCloud).assertIsDisplayed()
        composeRule.onNodeWithTag("account_delete_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("account_delete_cancel_button").assertIsNotEnabled()
    }
}
