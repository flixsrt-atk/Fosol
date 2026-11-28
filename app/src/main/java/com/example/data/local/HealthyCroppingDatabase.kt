package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CareReminderEntity::class,
        ScanCacheEntity::class,
        FarmCacheEntity::class,
        DiseaseGuideEntity::class,
        NearbyAgroCacheEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HealthyCroppingDatabase : RoomDatabase() {
    abstract fun careReminderDao(): CareReminderDao
    abstract fun scanCacheDao(): ScanCacheDao
    abstract fun farmCacheDao(): FarmCacheDao
    abstract fun diseaseGuideDao(): DiseaseGuideDao
    abstract fun nearbyAgroCacheDao(): NearbyAgroCacheDao

    companion object {
        @Volatile
        private var instance: HealthyCroppingDatabase? = null

        fun getInstance(context: Context): HealthyCroppingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HealthyCroppingDatabase::class.java,
                    "healthy_cropping.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
