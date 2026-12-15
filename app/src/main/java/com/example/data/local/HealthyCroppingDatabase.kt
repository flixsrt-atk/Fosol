package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CareReminderEntity::class,
        ScanCacheEntity::class,
        FarmCacheEntity::class,
        DiseaseGuideEntity::class,
        NearbyAgroCacheEntity::class,
        TreatmentPlanEntity::class,
        FarmWeatherCacheEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class HealthyCroppingDatabase : RoomDatabase() {
    abstract fun careReminderDao(): CareReminderDao
    abstract fun scanCacheDao(): ScanCacheDao
    abstract fun farmCacheDao(): FarmCacheDao
    abstract fun diseaseGuideDao(): DiseaseGuideDao
    abstract fun nearbyAgroCacheDao(): NearbyAgroCacheDao
    abstract fun treatmentPlanDao(): TreatmentPlanDao
    abstract fun farmWeatherCacheDao(): FarmWeatherCacheDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN imageIssue TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN trustLevel TEXT NOT NULL DEFAULT 'MEDIUM'")
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN candidateDiseasesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN recommendedProductsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN feedbackHelpful INTEGER")
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN feedbackReason TEXT")
                db.execSQL("ALTER TABLE scans_cache ADD COLUMN feedbackAtEpochMs INTEGER")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nearby_agro_cache_new` (
                        `userId` TEXT NOT NULL,
                        `locationLabel` TEXT,
                        `latitude` REAL,
                        `longitude` REAL,
                        `placesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        `richPlacesJson` TEXT NOT NULL,
                        `isApproximateLocation` INTEGER NOT NULL,
                        `latBucket` TEXT NOT NULL,
                        `lonBucket` TEXT NOT NULL,
                        `radiusMeters` INTEGER NOT NULL,
                        `categoriesKey` TEXT NOT NULL,
                        `cacheKey` TEXT NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `nearby_agro_cache_new` (
                        `userId`, `locationLabel`, `latitude`, `longitude`, `placesJson`,
                        `cachedAtEpochMs`, `richPlacesJson`, `isApproximateLocation`,
                        `latBucket`, `lonBucket`, `radiusMeters`, `categoriesKey`, `cacheKey`
                    )
                    SELECT
                        `userId`, `locationLabel`, `latitude`, `longitude`, `placesJson`,
                        `cachedAtEpochMs`, `richPlacesJson`, `isApproximateLocation`,
                        'legacy', 'legacy', 5000, 'ALL', `userId` || '|legacy'
                    FROM `nearby_agro_cache`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `nearby_agro_cache`")
                db.execSQL("ALTER TABLE `nearby_agro_cache_new` RENAME TO `nearby_agro_cache`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_nearby_agro_cache_userId_cachedAtEpochMs` ON `nearby_agro_cache` (`userId`, `cachedAtEpochMs`)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scans_cache_new` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `cropType` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL,
                        `cropVariety` TEXT,
                        `plantOverview` TEXT,
                        `farmerNotes` TEXT,
                        `farmId` TEXT,
                        `farmName` TEXT,
                        `thumbBase64` TEXT,
                        `locationLabel` TEXT,
                        `latitude` REAL,
                        `longitude` REAL,
                        `nearbySummary` TEXT,
                        `nearbyAgroPlacesJson` TEXT NOT NULL,
                        `diseaseName` TEXT NOT NULL,
                        `scientificName` TEXT NOT NULL,
                        `healthStatus` TEXT NOT NULL,
                        `confidencePercent` INTEGER NOT NULL,
                        `summary` TEXT NOT NULL,
                        `symptomsJson` TEXT NOT NULL,
                        `immediateActionsJson` TEXT NOT NULL,
                        `preventionTipsJson` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `treatmentStartedAtEpochMs` INTEGER,
                        `parentScanId` TEXT,
                        `lastFollowUpScanId` TEXT,
                        `recoveryProbability` INTEGER,
                        `imageIssue` TEXT NOT NULL,
                        `trustLevel` TEXT NOT NULL,
                        `candidateDiseasesJson` TEXT NOT NULL,
                        `recommendedProductsJson` TEXT NOT NULL,
                        `feedbackHelpful` INTEGER,
                        `feedbackReason` TEXT,
                        `feedbackAtEpochMs` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `isPendingEnrichment` INTEGER NOT NULL,
                        `localImagePath` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `scans_cache_new` (
                        `id`, `userId`, `cropType`, `cropDisplayName`, `cropVariety`,
                        `plantOverview`, `farmerNotes`, `farmId`, `farmName`, `thumbBase64`,
                        `locationLabel`, `latitude`, `longitude`, `nearbySummary`, `nearbyAgroPlacesJson`,
                        `diseaseName`, `scientificName`, `healthStatus`, `confidencePercent`, `summary`,
                        `symptomsJson`, `immediateActionsJson`, `preventionTipsJson`, `languageCode`,
                        `treatmentStartedAtEpochMs`, `parentScanId`, `lastFollowUpScanId`,
                        `recoveryProbability`, `imageIssue`, `trustLevel`, `candidateDiseasesJson`,
                        `recommendedProductsJson`, `feedbackHelpful`, `feedbackReason`,
                        `feedbackAtEpochMs`, `createdAtEpochMs`, `updatedAtEpochMs`,
                        `isPendingEnrichment`, `localImagePath`
                    )
                    SELECT
                        `id`, `userId`, `cropType`, `cropDisplayName`, `cropVariety`,
                        `plantOverview`, `farmerNotes`, `farmId`, `farmName`,
                        CASE WHEN length(`imageBase64`) <= 25000 THEN `imageBase64` ELSE NULL END,
                        `locationLabel`, `latitude`, `longitude`, `nearbySummary`, `nearbyAgroPlacesJson`,
                        `diseaseName`, `scientificName`, `healthStatus`, `confidencePercent`, `summary`,
                        `symptomsJson`, `immediateActionsJson`, `preventionTipsJson`, `languageCode`,
                        `treatmentStartedAtEpochMs`, `parentScanId`, `lastFollowUpScanId`,
                        `recoveryProbability`, `imageIssue`, `trustLevel`, `candidateDiseasesJson`,
                        `recommendedProductsJson`, `feedbackHelpful`, `feedbackReason`,
                        `feedbackAtEpochMs`, `createdAtEpochMs`, `updatedAtEpochMs`,
                        `isPendingEnrichment`, `localImagePath`
                    FROM `scans_cache`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `scans_cache`")
                db.execSQL("ALTER TABLE `scans_cache_new` RENAME TO `scans_cache`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_scans_cache_userId_createdAtEpochMs` ON `scans_cache` (`userId`, `createdAtEpochMs`)"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `plantingDateEpochMs` INTEGER")
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `growthStage` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `areaValue` REAL")
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `areaUnit` TEXT")
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `expectedHarvestDateEpochMs` INTEGER")
                db.execSQL("ALTER TABLE `farms_cache` ADD COLUMN `weatherAlertsMuted` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `care_reminders` ADD COLUMN `planId` TEXT")
                db.execSQL("ALTER TABLE `care_reminders` ADD COLUMN `followUpCheckpoint` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `treatment_plans` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `scanId` TEXT NOT NULL,
                        `farmId` TEXT,
                        `cropDisplayName` TEXT NOT NULL,
                        `diseaseName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `followUpDaysCsv` TEXT NOT NULL,
                        `consecutiveWorseCount` INTEGER NOT NULL,
                        `latestRecoveryPercent` INTEGER,
                        `startedAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingCloudSync` INTEGER NOT NULL,
                        `existsOnCloud` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_treatment_plans_userId_scanId` ON `treatment_plans` (`userId`, `scanId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_treatment_plans_userId_farmId` ON `treatment_plans` (`userId`, `farmId`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farm_weather_cache` (
                        `farmId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `reportJson` TEXT NOT NULL,
                        `riskLevel` TEXT NOT NULL,
                        `spraySuitable` INTEGER NOT NULL,
                        `fetchedAtEpochMs` INTEGER NOT NULL,
                        `lastAlertedDayKey` TEXT,
                        PRIMARY KEY(`farmId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_farm_weather_cache_userId_farmId` ON `farm_weather_cache` (`userId`, `farmId`)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scans_cache` ADD COLUMN `photoHash` TEXT")
                db.execSQL("ALTER TABLE `scans_cache` ADD COLUMN `qualityStatus` TEXT")
            }
        }

        @Volatile
        private var instance: HealthyCroppingDatabase? = null

        fun getInstance(context: Context): HealthyCroppingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HealthyCroppingDatabase::class.java,
                    "healthy_cropping.db"
                )
                    .addMigrations(
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
