package com.example.data.offline

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.location.LocationPrivacy
import com.example.data.location.LocationSnapshot
import com.example.data.location.NearbyContextReport
import com.example.data.location.NearbyLocatorService
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.model.CropType
import com.example.data.model.ScanRecord
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ReminderRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

object ProcessSyncLock {
    val mutex = Mutex()
}

object OfflineSyncScheduler {
    private const val UNIQUE_WORK_NAME = "healthy_cropping_offline_sync"

    fun enqueueConnectedSync(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }.onFailure { e ->
            Log.w("OfflineSyncScheduler", "WorkManager enqueue skipped", e)
        }
    }
}

class OfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = Firebase.auth.currentUser ?: return Result.success()
        val userId = currentUser.uid
        val networkMonitor = NetworkMonitor(applicationContext)
        return try {
            if (!networkMonitor.refresh()) {
                return Result.retry()
            }

            var needsRetry = false
            ProcessSyncLock.mutex.withLock {
                if (!networkMonitor.refresh()) {
                    needsRetry = true
                    return@withLock
                }

                val roomDb = HealthyCroppingDatabase.getInstance(applicationContext)
                val firestore = FirebaseFirestore.getInstance(
                    applicationContext.getString(R.string.firestore_database_id)
                )
                val notificationHelper = ScanNotificationHelper(applicationContext)
                val farmRepo = FarmAndScanRepository(
                    db = firestore,
                    isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                    scanCacheDao = roomDb.scanCacheDao(),
                    farmCacheDao = roomDb.farmCacheDao(),
                    appContext = applicationContext
                )
                val reminderRepo = ReminderRepository(
                    context = applicationContext,
                    db = firestore,
                    isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                    dao = roomDb.careReminderDao(),
                    notificationHelper = notificationHelper
                )
                val pendingQueue = PendingScanQueue(applicationContext)
                val aiRepo = CropAiRepository(applicationContext)
                val nearbyLocator = NearbyLocatorService(
                    context = applicationContext,
                    nearbyAgroCacheDao = roomDb.nearbyAgroCacheDao()
                )

                farmRepo.resumeNetworkSync()
                runCatching { reminderRepo.syncWithFirestore(userId) }

                val knownFarms = roomDb.farmCacheDao().getSnapshot(userId).map { it.toDomain() }
                val knownScans = roomDb.scanCacheDao().getSnapshot(userId).map { it.toDomain() }
                val pendingItems = pendingQueue.getPendingForUser(userId)
                val syncedRecords = mutableListOf<ScanRecord>()

                for (item in pendingItems) {
                    if (!networkMonitor.refresh()) {
                        needsRetry = true
                        break
                    }
                    val bitmap = pendingQueue.loadBitmap(item.imagePath)
                    if (bitmap == null) {
                        pendingQueue.remove(item.id)
                        continue
                    }

                    val itemLang = AppLanguage.fromCode(item.languageCode)
                    val strings = stringsFor(itemLang)
                    val farmHint = knownFarms.firstOrNull { it.id == item.farmId }?.location ?: item.locationLabel
                    val parentScan = item.parentScanId?.let { pId -> knownScans.firstOrNull { it.id == pId } }
                    val snapshot = LocationSnapshot(
                        latitude = item.latitude,
                        longitude = item.longitude,
                        locationLabel = item.locationLabel
                    )
                    val nearbyContext = withTimeoutOrNull(9_000L) {
                        nearbyLocator.resolveNearbyContext(
                            snapshot = snapshot,
                            farmLocationHint = farmHint,
                            language = itemLang,
                            userId = userId
                        )
                    } ?: NearbyContextReport(
                        locationLabel = item.locationLabel ?: farmHint,
                        latitude = item.latitude,
                        longitude = item.longitude
                    )
                    val encodedImage = withContext(Dispatchers.Default) {
                        ScanImageCodec.encodeToBase64(bitmap)
                    }
                    val encodedThumb = withContext(Dispatchers.Default) {
                        ScanImageCodec.encodeThumbnailBase64(bitmap)
                    }

                    val aiResult = aiRepo.diagnoseCropImage(
                        bitmap = bitmap,
                        cropType = item.cropType,
                        cropVariety = item.cropVariety,
                        farmerNotes = item.farmerNotes,
                        language = itemLang,
                        nearbyContext = nearbyContext,
                        parentScan = parentScan,
                        imageSource = com.example.data.firebase.ScanImageSource.OFFLINE_SYNC,
                        isOnlineHint = true
                    )

                    aiResult.fold(
                        onSuccess = { diagnosis ->
                            val resolvedCrop = when {
                                diagnosis.detectedCropCategory != CropType.AUTO -> diagnosis.detectedCropCategory
                                item.cropType != CropType.AUTO -> item.cropType
                                else -> CropType.OTHER
                            }
                            val resolvedDisplayName = diagnosis.detectedCropName
                                .trim()
                                .ifBlank { resolvedCrop.label(strings) }
                            val resolvedVariety = diagnosis.detectedVariety
                                .ifBlank { item.cropVariety.orEmpty() }
                                .takeIf { it.isNotBlank() }
                            val resolvedOverview = diagnosis.plantOverview.trim().takeIf { it.isNotBlank() }
                            val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(
                                nearbyContext.latitude,
                                nearbyContext.longitude
                            )
                            val draftScan = ScanRecord(
                                userId = userId,
                                cropType = resolvedCrop.wireName,
                                cropDisplayName = resolvedDisplayName,
                                cropVariety = resolvedVariety,
                                plantOverview = resolvedOverview,
                                farmerNotes = item.farmerNotes,
                                farmId = item.farmId,
                                farmName = item.farmName,
                                imageBase64 = null,
                                locationLabel = nearbyContext.locationLabel,
                                latitude = coarseLat,
                                longitude = coarseLon,
                                nearbySummary = diagnosis.nearbySolutionsAdvisory.takeIf { it.isNotBlank() },
                                nearbyAgroPlaces = nearbyContext.nearbyAgroPlaces,
                                diseaseName = diagnosis.diseaseName,
                                scientificName = diagnosis.scientificName,
                                healthStatus = diagnosis.healthStatus.wireName,
                                confidencePercent = diagnosis.confidencePercent.toLong(),
                                recoveryProbability = diagnosis.recoveryProbability?.toLong(),
                                parentScanId = item.parentScanId,
                                summary = diagnosis.summary,
                                symptoms = diagnosis.symptoms,
                                immediateActions = diagnosis.immediateActions,
                                preventionTips = diagnosis.preventionTips,
                                languageCode = itemLang.code,
                                imageIssue = diagnosis.imageIssue.wireName,
                                trustLevel = diagnosis.trustLevel.wireName,
                                candidateDiseases = diagnosis.candidateDiseases.map { it.toWireString() },
                                recommendedProducts = diagnosis.recommendedProducts.map { it.toWireString() },
                                thumbBase64 = encodedThumb
                            )
                            val saveResult = farmRepo.saveScan(
                                userId = userId,
                                scan = draftScan,
                                fullImageBase64 = encodedImage
                            )
                            if (saveResult.isSuccess) {
                                val saved = saveResult.getOrNull() ?: draftScan
                                if (!item.parentScanId.isNullOrBlank() && saved.id.isNotBlank()) {
                                    farmRepo.linkFollowUpScan(userId, item.parentScanId, saved.id)
                                }
                                pendingQueue.remove(item.id)
                                syncedRecords.add(saved)
                            } else {
                                pendingQueue.updateError(item.id, saveResult.exceptionOrNull()?.message)
                                needsRetry = true
                            }
                        },
                        onFailure = { err ->
                            pendingQueue.updateError(item.id, err.localizedMessage)
                            needsRetry = true
                        }
                    )
                }

                if (syncedRecords.isNotEmpty()) {
                    farmRepo.resumeNetworkSync()
                    val lang = runCatching { LanguageRepository(applicationContext).languageFlow.first() }
                        .getOrDefault(AppLanguage.BANGLA)
                    notificationHelper.notifySyncedResults(syncedRecords, lang)
                }
            }

            if (needsRetry) Result.retry() else Result.success()
        } finally {
            networkMonitor.unregister()
        }
    }
}
