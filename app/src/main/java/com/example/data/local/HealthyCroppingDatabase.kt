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
        NearbyAgroCacheEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class HealthyCroppingDatabase : RoomDatabase() {
    abstract fun careReminderDao(): CareReminderDao
    abstract fun scanCacheDao(): ScanCacheDao
    abstract fun farmCacheDao(): FarmCacheDao
    abstract fun diseaseGuideDao(): DiseaseGuideDao
    abstract fun nearbyAgroCacheDao(): NearbyAgroCacheDao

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

        @Volatile
        private var instance: HealthyCroppingDatabase? = null

        fun getInstance(context: Context): HealthyCroppingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HealthyCroppingDatabase::class.java,
                    "healthy_cropping.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
