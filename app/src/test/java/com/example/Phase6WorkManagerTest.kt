package com.example

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.local.FarmCacheEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.ScanCacheEntity
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.offline.OfflineSyncScheduler
import com.example.data.offline.OfflineSyncWorker
import com.example.data.offline.ProcessSyncLock
import com.example.data.weather.DailyWeatherDay
import com.example.data.weather.WeatherAlertWorker
import com.example.data.weather.WeatherProvider
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6WorkManagerTest {

    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
    }

    @After
    fun tearDown() {
        runCatching {
            workManager.cancelAllWork().result.get()
        }
    }

    @Test
    fun `ProcessSyncLock mutex serializes concurrent sync executions without overlap`() = runBlocking {
        val activeCount = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)

        val jobs = (1..4).map {
            async {
                ProcessSyncLock.mutex.withLock {
                    val now = activeCount.incrementAndGet()
                    maxConcurrent.updateAndGet { prev -> maxOf(prev, now) }
                    delay(20L)
                    activeCount.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()

        assertEquals(0, activeCount.get())
        assertEquals(1, maxConcurrent.get())
    }

    @Test
    fun `OfflineSyncScheduler enqueues unique connected work and OfflineSyncWorker handles unauthenticated user`() = runBlocking {
        OfflineSyncScheduler.enqueueConnectedSync(context)

        val workInfos = workManager
            .getWorkInfosForUniqueWork("healthy_cropping_offline_sync")
            .get()
        assertFalse(workInfos.isEmpty())
        val first = workInfos.first()
        assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
        assertTrue(first.state == WorkInfo.State.ENQUEUED || first.state == WorkInfo.State.RUNNING)

        val worker = TestListenableWorkerBuilder<OfflineSyncWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `WeatherAlertWorker enqueueDaily and cancel manage unique periodic work with network constraint`() {
        WeatherAlertWorker.enqueueDaily(context)

        val scheduled = workManager
            .getWorkInfosForUniqueWork("daily_farm_weather_risk_check")
            .get()
        assertEquals(1, scheduled.size)
        assertEquals(NetworkType.CONNECTED, scheduled.first().constraints.requiredNetworkType)

        WeatherAlertWorker.cancel(context)
        val afterCancel = workManager
            .getWorkInfosForUniqueWork("daily_farm_weather_risk_check")
            .get()
        assertEquals(WorkInfo.State.CANCELLED, afterCancel.first().state)
    }

    @Test
    fun `WeatherAlertWorker executes cleanly without user and caches daily alerts once per day while respecting muted farms`() = runBlocking {
        val worker = TestListenableWorkerBuilder<WeatherAlertWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())

        val db = HealthyCroppingDatabase.getInstance(context)
        val uid = "wm_weather_user"
        db.farmCacheDao().deleteAllForUser(uid)
        db.scanCacheDao().deleteAllForUser(uid)
        db.farmWeatherCacheDao().deleteAllForUser(uid)

        db.farmCacheDao().upsertAll(
            listOf(
                FarmCacheEntity(
                    id = "farm_active",
                    userId = uid,
                    name = "North Plot",
                    location = "Gazipur",
                    primaryCrop = CropType.RICE.wireName,
                    plotCount = 1,
                    notes = "",
                    weatherAlertsMuted = false,
                    createdAtEpochMs = 1_000L,
                    updatedAtEpochMs = 1_000L
                ),
                FarmCacheEntity(
                    id = "farm_muted",
                    userId = uid,
                    name = "South Muted Plot",
                    location = "Bogura",
                    primaryCrop = CropType.POTATO.wireName,
                    plotCount = 1,
                    notes = "",
                    weatherAlertsMuted = true,
                    createdAtEpochMs = 1_000L,
                    updatedAtEpochMs = 1_000L
                )
            )
        )
        db.scanCacheDao().upsert(
            ScanCacheEntity(
                id = "s_severe",
                userId = uid,
                farmId = "farm_active",
                farmName = "North Plot",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Rice Blast",
                scientificName = "Magnaporthe oryzae",
                healthStatus = HealthStatus.SEVERE.wireName,
                confidencePercent = 90L,
                summary = "Severe blast",
                languageCode = AppLanguage.ENGLISH.code,
                createdAtEpochMs = System.currentTimeMillis(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )

        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val highHumidityProvider = object : WeatherProvider {
            override val attributionText: String = "Weather data by Open-Meteo.com"
            override suspend fun fetchForecast(
                latitude: Double,
                longitude: Double,
                locationLabel: String
            ): Result<WeatherReport> = Result.success(
                WeatherReport(
                    locationLabel = locationLabel,
                    latitude = latitude,
                    longitude = longitude,
                    temperatureC = 26.0,
                    apparentTemperatureC = 28.0,
                    humidityPercent = 92,
                    windSpeedKmh = 6.0,
                    precipitationMm = 14.0,
                    rainProbPercent = 85,
                    weatherCode = 65,
                    riskLevel = WeatherRiskLevel.HIGH,
                    spraySuitable = false,
                    fetchedAtEpochMs = System.currentTimeMillis(),
                    dailyForecast = listOf(
                        DailyWeatherDay(
                            dateIso = todayIso,
                            weatherCode = 65,
                            tempMinC = 22.0,
                            tempMaxC = 28.0,
                            rainProbPercent = 85,
                            precipitationMm = 14.0,
                            humidityMeanPercent = 90
                        )
                    ),
                    weatherWindow = listOf(
                        DailyWeatherDay(
                            dateIso = todayIso,
                            weatherCode = 65,
                            tempMinC = 22.0,
                            tempMaxC = 28.0,
                            rainProbPercent = 85,
                            precipitationMm = 14.0,
                            humidityMeanPercent = 90
                        )
                    )
                )
            )
        }

        WeatherAlertWorker.refreshAndAlertFarms(
            context = context,
            userId = uid,
            language = AppLanguage.ENGLISH,
            notifyUser = true,
            weatherProvider = highHumidityProvider
        )

        val activeCache = db.farmWeatherCacheDao().getByFarmId("farm_active")
        val mutedCache = db.farmWeatherCacheDao().getByFarmId("farm_muted")
        assertNotNull(activeCache)
        assertNotNull(mutedCache)
        assertEquals(todayIso, activeCache!!.lastAlertedDayKey)
        assertNull("Muted farm must not record an alert notification day key", mutedCache!!.lastAlertedDayKey)

        // Second run same day keeps the same lastAlertedDayKey without error
        WeatherAlertWorker.refreshAndAlertFarms(
            context = context,
            userId = uid,
            language = AppLanguage.ENGLISH,
            notifyUser = true,
            weatherProvider = highHumidityProvider
        )
        val afterSecondRun = db.farmWeatherCacheDao().getByFarmId("farm_active")
        assertEquals(todayIso, afterSecondRun?.lastAlertedDayKey)
    }
}
