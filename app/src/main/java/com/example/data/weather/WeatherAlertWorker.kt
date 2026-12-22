package com.example.data.weather

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.FarmWeatherCacheEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.location.LocationPrivacy
import com.example.data.location.NearbyLocatorService
import com.example.data.model.HealthStatus
import com.example.data.model.TreatmentPlanStatus
import com.example.data.repository.LanguageRepository
import com.example.i18n.AppLanguage
import com.example.notifications.ScanNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class WeatherAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val language = LanguageRepository(applicationContext).languageFlow.firstOrNull()
            ?: AppLanguage.BANGLA
        return try {
            // Background worker never downloads weather; it only evaluates cached forecasts <= 48h old.
            refreshAndAlertFarms(
                context = applicationContext,
                userId = uid,
                language = language,
                notifyUser = true,
                weatherProvider = null
            )
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Daily weather risk worker failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "WeatherAlertWorker"
        private const val UNIQUE_WORK_NAME = "daily_farm_weather_risk_check"
        const val MAX_CACHE_AGE_MS: Long = 48L * 60L * 60L * 1000L

        fun enqueueDaily(context: Context) {
            // No network constraint: worker only evaluates the last cached forecast.
            val constraints = Constraints.Builder().build()
            val request = PeriodicWorkRequestBuilder<WeatherAlertWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }

        suspend fun refreshAndAlertFarms(
            context: Context,
            userId: String,
            language: AppLanguage,
            notifyUser: Boolean,
            weatherProvider: WeatherProvider? = null,
            clockMs: () -> Long = { System.currentTimeMillis() }
        ) {
            val appCtx = context.applicationContext
            val db = HealthyCroppingDatabase.getInstance(appCtx)
            val farms = db.farmCacheDao().getSnapshot(userId).map { it.toDomain() }
            if (farms.isEmpty()) return

            val scans = db.scanCacheDao().getSnapshot(userId).map { it.toDomain() }
            val plans = db.treatmentPlanDao().getAllSnapshot(userId).map { it.toDomain() }
            val weatherCacheDao = db.farmWeatherCacheDao()
            val locator = if (weatherProvider != null) NearbyLocatorService(appCtx) else null
            val notificationHelper = ScanNotificationHelper(appCtx)
            val nowMs = clockMs()
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
            val globalCachedJson = if (weatherProvider == null) {
                LanguageRepository(appCtx).cachedWeatherJsonFlow.firstOrNull()
            } else {
                null
            }

            farms.forEach { farm ->
                val existingCache = weatherCacheDao.getByFarmId(farm.id)
                val report = if (weatherProvider != null && locator != null) {
                    val hint = farm.location.takeIf { it.isNotBlank() }
                    val coords = locator.resolveCoordinatesForWeather(hint, language)
                    val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(
                        coords.latitude ?: WeatherRepository.DEFAULT_LAT,
                        coords.longitude ?: WeatherRepository.DEFAULT_LON
                    )
                    val lat = coarseLat ?: WeatherRepository.DEFAULT_LAT
                    val lon = coarseLon ?: WeatherRepository.DEFAULT_LON
                    val label = farm.location.ifBlank { coords.locationLabel ?: farm.name }
                    weatherProvider.fetchForecast(lat, lon, label).getOrNull() ?: return@forEach
                } else {
                    val cachedRaw = existingCache?.reportJson?.takeIf { it.isNotBlank() }
                        ?: globalCachedJson?.takeIf { it.isNotBlank() }
                        ?: return@forEach
                    val decoded = WeatherRepository.decodeReportJson(cachedRaw, asCache = true)
                        ?: return@forEach
                    val ageMs = nowMs - decoded.fetchedAtEpochMs
                    if (decoded.fetchedAtEpochMs <= 0L || ageMs > MAX_CACHE_AGE_MS) {
                        return@forEach
                    }
                    decoded
                }

                val farmScans = scans.filter { it.farmId == farm.id }
                val recentSevere = farmScans.count { it.statusEnum() == HealthStatus.SEVERE }
                val openPlans = plans.count {
                    it.farmId == farm.id && it.statusEnum() != TreatmentPlanStatus.COMPLETED
                }
                val assessment = WeatherRiskScorer.scoreFarmRiskDetailed(
                    context = appCtx,
                    report = report,
                    farm = farm,
                    recentSevereCount = recentSevere,
                    openPlansCount = openPlans,
                    activeDiseaseHints = farmScans.take(5).mapNotNull {
                        it.diseaseName.takeIf { d -> d.isNotBlank() }
                    }
                )
                val riskLevel = assessment.riskLevel
                val spraySuitable = assessment.spraySuitable
                val scoredReport = report.copy(
                    riskLevel = riskLevel,
                    spraySuitable = spraySuitable
                )

                val shouldNotify = notifyUser &&
                    !farm.weatherAlertsMuted &&
                    (riskLevel == WeatherRiskLevel.MODERATE || riskLevel == WeatherRiskLevel.HIGH) &&
                    existingCache?.lastAlertedDayKey != todayKey

                val nextAlertKey = if (shouldNotify) todayKey else existingCache?.lastAlertedDayKey

                weatherCacheDao.upsert(
                    FarmWeatherCacheEntity(
                        farmId = farm.id,
                        userId = userId,
                        reportJson = WeatherRepository.encodeReportJson(scoredReport),
                        riskLevel = riskLevel.name,
                        spraySuitable = spraySuitable,
                        fetchedAtEpochMs = scoredReport.fetchedAtEpochMs,
                        lastAlertedDayKey = nextAlertKey
                    )
                )

                if (shouldNotify) {
                    notificationHelper.notifyFarmWeatherRisk(
                        farmId = farm.id,
                        farmName = farm.name,
                        riskLevel = riskLevel,
                        language = language
                    )
                }
            }
        }
    }
}
