package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.FarmCacheDao
import com.example.data.local.ScanCacheDao
import com.example.data.local.toCacheEntity
import com.example.data.model.FarmRecord
import com.example.data.model.FeedbackReason
import com.example.data.model.FeedbackSubmission
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.offline.ScanImageCodec
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class ScanPageResult(
    val scans: List<ScanRecord>,
    val lastCursor: DocumentSnapshot? = null,
    val hasMore: Boolean = false,
    val fromOfflineCache: Boolean = false
)

open class FarmAndScanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true },
    private val scanCacheDao: ScanCacheDao? = null,
    private val farmCacheDao: FarmCacheDao? = null,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    private fun requireAuthorizedUser(expectedUid: String): String {
        val currentUid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(currentUid == expectedUid) { "Signed-in user changed; refusing cross-user operation." }
        return currentUid
    }

    /**
     * Firestore Android SDK persists writes to local disk cache immediately and syncs automatically
     * once connectivity returns. Waiting briefly prevents UI hangs while still surfacing immediate
     * rule/validation errors when online.
     */
    private suspend fun <T> awaitOfflineSafe(
        task: Task<T>,
        operationType: OperationType,
        docPath: String,
        onlineTimeoutMs: Long = 2500L
    ) {
        task.addOnFailureListener { error ->
            handleFirestoreError(error, operationType, docPath)
        }
        val waitMillis = if (isOnlineProvider()) onlineTimeoutMs else 150L
        withTimeoutOrNull(waitMillis) {
            task.await()
        }
    }

    /**
     * Nudges Firestore's internal transport after an offline -> online transition and flushes
     * any locally cached Farm or Scan mutations to Cloud Firestore.
     */
    suspend fun resumeNetworkSync(): Boolean {
        return try {
            withTimeoutOrNull(4000L) {
                db.enableNetwork().await()
            }
            withTimeoutOrNull(12_000L) {
                db.waitForPendingWrites().await()
                true
            } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    open fun observeFarms(userId: String): Flow<List<FarmRecord>> =
        db.collection("users").document(userId).collection("farms")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FarmRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .onEach { farms ->
                farmCacheDao?.let { dao ->
                    runCatching {
                        dao.replaceUserFarms(
                            userId = userId,
                            farms = farms.filter { it.id.isNotBlank() }.map { it.toCacheEntity() }
                        )
                    }
                }
            }
            .onStart {
                val cached = farmCacheDao?.let { dao ->
                    runCatching { dao.getSnapshot(userId).map { it.toDomain() } }.getOrNull()
                }
                if (!cached.isNullOrEmpty()) {
                    emit(cached)
                }
            }
            .catch { err ->
                val cached = farmCacheDao?.let { dao ->
                    runCatching { dao.getSnapshot(userId).map { it.toDomain() } }.getOrNull()
                }
                if (cached != null) {
                    emit(cached)
                } else {
                    throw err
                }
            }

    open fun observeScans(userId: String): Flow<List<ScanRecord>> =
        db.collection("users").document(userId).collection("scans")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ScanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .onEach { scans ->
                scanCacheDao?.let { dao ->
                    runCatching {
                        dao.upsertAll(
                            scans.filter { it.id.isNotBlank() }
                                .map { it.toCacheEntity(isPendingEnrichment = false) }
                        )
                        dao.trimToLimit(userId, 200)
                    }
                }
            }
            .onStart {
                val cached = scanCacheDao?.let { dao ->
                    runCatching { dao.getSnapshot(userId).map { it.toDomain() } }.getOrNull()
                }
                if (!cached.isNullOrEmpty()) {
                    emit(cached)
                }
            }
            .catch { err ->
                val cached = scanCacheDao?.let { dao ->
                    runCatching { dao.getSnapshot(userId).map { it.toDomain() } }.getOrNull()
                }
                if (cached != null) {
                    emit(cached)
                } else {
                    throw err
                }
            }

    suspend fun fetchScansPage(
        userId: String,
        statusFilter: HealthStatus? = null,
        limitCount: Int = 30,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<ScanPageResult> {
        val docPath = "users/$userId/scans"
        return try {
            val uid = requireAuthorizedUser(userId)
            val safeLimit = limitCount.coerceIn(1, 50)
            if (!isOnlineProvider()) {
                val cached = scanCacheDao?.getSnapshot(uid)
                    ?.map { it.toDomain() }
                    ?.filter { statusFilter == null || it.statusEnum() == statusFilter }
                    .orEmpty()
                return Result.success(
                    ScanPageResult(
                        scans = if (startAfterDoc == null) cached.take(safeLimit) else emptyList(),
                        lastCursor = null,
                        hasMore = false,
                        fromOfflineCache = true
                    )
                )
            }

            var query: Query = db.collection("users").document(uid).collection("scans")
            if (statusFilter != null) {
                query = query.whereEqualTo("healthStatus", statusFilter.wireName)
            }
            query = query.orderBy("createdAt", Query.Direction.DESCENDING)
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            query = query.limit((safeLimit + 1).toLong())

            val snapshot = withTimeoutOrNull(8_000L) { query.get().await() }
            if (snapshot == null) {
                val cached = scanCacheDao?.getSnapshot(uid)
                    ?.map { it.toDomain() }
                    ?.filter { statusFilter == null || it.statusEnum() == statusFilter }
                    .orEmpty()
                return Result.success(
                    ScanPageResult(
                        scans = if (startAfterDoc == null) cached.take(safeLimit) else emptyList(),
                        lastCursor = null,
                        hasMore = false,
                        fromOfflineCache = true
                    )
                )
            }

            val allDocs = snapshot.documents
            val pageDocs = allDocs.take(safeLimit)
            val scans = pageDocs.mapNotNull { doc ->
                runCatching {
                    doc.toObject(ScanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.getOrNull()
            }
            if (scans.isNotEmpty()) {
                runCatching {
                    scanCacheDao?.let { dao ->
                        dao.upsertAll(scans.map { it.toCacheEntity(isPendingEnrichment = false) })
                        dao.trimToLimit(uid, 200)
                    }
                }
            }
            Result.success(
                ScanPageResult(
                    scans = scans,
                    lastCursor = pageDocs.lastOrNull(),
                    hasMore = allDocs.size > safeLimit,
                    fromOfflineCache = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            val cached = runCatching {
                scanCacheDao?.getSnapshot(userId)
                    ?.map { it.toDomain() }
                    ?.filter { statusFilter == null || it.statusEnum() == statusFilter }
            }.getOrNull()
            if (cached != null && startAfterDoc == null) {
                Result.success(
                    ScanPageResult(
                        scans = cached.take(limitCount.coerceIn(1, 50)),
                        lastCursor = null,
                        hasMore = false,
                        fromOfflineCache = true
                    )
                )
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun searchCachedScans(userId: String, query: String): List<ScanRecord> {
        return runCatching {
            scanCacheDao?.searchCachedScans(userId, query.trim())?.map { it.toDomain() } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun fetchFullScanPhotoBase64(
        userId: String,
        scan: ScanRecord,
        context: Context? = appContext
    ): String? {
        val scanId = scan.id
        // 1. Pre-migration legacy inline imageBase64 field fallback
        val legacyInline = scan.imageBase64?.takeIf { it.isNotBlank() }
        if (legacyInline != null) {
            if (context != null && scanId.isNotBlank()) {
                ScanImageCodec.putDiskCachedImageBase64(context, scanId, legacyInline)
            }
            return legacyInline
        }
        if (scanId.isBlank()) return null

        // 2. Bounded 50 MB on-disk LRU cache (works offline for viewed scans)
        if (context != null) {
            ScanImageCodec.getDiskCachedImageBase64(context, scanId)?.let { return it }
        }

        // 3. Lazy load from /users/{uid}/scans/{scanId}/media/main
        if (userId.isBlank()) return null
        val mediaRef = db.collection("users").document(userId)
            .collection("scans").document(scanId)
            .collection("media").document("main")
        val docPath = mediaRef.path

        return try {
            val uid = auth.currentUser?.uid
            if (uid != userId) return null

            val snapshot = if (!isOnlineProvider()) {
                runCatching { mediaRef.get(Source.CACHE).await() }.getOrNull()
            } else {
                withTimeoutOrNull(8_000L) { mediaRef.get().await() }
                    ?: runCatching { mediaRef.get(Source.CACHE).await() }.getOrNull()
            }

            val remoteBase64 = snapshot?.getString("imageBase64")?.takeIf { it.isNotBlank() }
            if (remoteBase64 != null && context != null) {
                ScanImageCodec.putDiskCachedImageBase64(context, scanId, remoteBase64)
            }
            remoteBase64
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            null
        }
    }

    suspend fun loadFullScanBitmap(
        userId: String,
        scan: ScanRecord,
        context: Context? = appContext
    ): Bitmap? {
        if (scan.id.isNotBlank()) {
            ScanImageCodec.getCachedBitmapForScan(scan.id)?.let { return it }
        }
        val fullBase64 = fetchFullScanPhotoBase64(userId, scan, context) ?: return null
        val decoded = ScanImageCodec.decodeFromBase64Async(fullBase64) ?: return null
        if (scan.id.isNotBlank()) {
            ScanImageCodec.putCachedBitmapForScan(scan.id, decoded)
        }
        return decoded
    }

    suspend fun migrateLegacyScansIfNeeded(
        userId: String,
        languageRepo: LanguageRepository?,
        context: Context? = appContext
    ) {
        if (userId.isBlank() || !isOnlineProvider()) return
        if (auth.currentUser?.uid != userId) return
        if (languageRepo?.isMediaMigrationDone(userId) == true) return

        val scansCol = db.collection("users").document(userId).collection("scans")
        var cursorId = languageRepo?.getMediaMigrationCursor(userId)?.takeIf { it.isNotBlank() }

        try {
            while (isOnlineProvider() && auth.currentUser?.uid == userId) {
                var query = scansCol.orderBy(FieldPath.documentId()).limit(20L)
                if (cursorId != null) {
                    query = query.startAfter(cursorId)
                }
                val pageSnap = withTimeoutOrNull(10_000L) { query.get().await() } ?: return
                val docs = pageSnap.documents
                if (docs.isEmpty()) {
                    languageRepo?.setMediaMigrationDone(userId, true)
                    return
                }

                for (doc in docs) {
                    if (!isOnlineProvider() || auth.currentUser?.uid != userId) return

                    val legacyBase64 = doc.getString("imageBase64")?.takeIf { it.isNotBlank() }
                    if (legacyBase64 != null) {
                        val safeMediaBase64 = legacyBase64.takeIf { it.length <= 160_000 }
                        val existingThumb = doc.getString("thumbBase64")
                            ?.takeIf { it.isNotBlank() && it.length <= 25_000 }
                        val resolvedThumb = existingThumb
                            ?: ScanImageCodec.encodeThumbnailFromBase64(legacyBase64)
                                ?.takeIf { it.length <= 25_000 }

                        val mediaRef = doc.reference.collection("media").document("main")
                        val existingMedia = withTimeoutOrNull(5_000L) { mediaRef.get().await() }
                        val batch = db.batch()
                        if (safeMediaBase64 != null && existingMedia?.exists() != true) {
                            batch.set(
                                mediaRef,
                                mapOf(
                                    "userId" to userId,
                                    "imageBase64" to safeMediaBase64,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        val scanUpdate = mutableMapOf<String, Any>(
                            "imageBase64" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (resolvedThumb != null) {
                            scanUpdate["thumbBase64"] = resolvedThumb
                        }
                        batch.update(doc.reference, scanUpdate)

                        withTimeoutOrNull(8_000L) { batch.commit().await() } ?: return

                        if (context != null && safeMediaBase64 != null) {
                            ScanImageCodec.putDiskCachedImageBase64(context, doc.id, safeMediaBase64)
                        }
                        runCatching {
                            val domain = doc.toObject(
                                ScanRecord::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.copy(id = doc.id, imageBase64 = null, thumbBase64 = resolvedThumb)
                            if (domain != null) {
                                scanCacheDao?.upsert(domain.toCacheEntity(isPendingEnrichment = false))
                            }
                        }
                    }

                    cursorId = doc.id
                    languageRepo?.setMediaMigrationCursor(userId, doc.id)
                }

                if (docs.size < 20) {
                    languageRepo?.setMediaMigrationDone(userId, true)
                    return
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/scans")
        }
    }

    suspend fun addFarm(userId: String, farm: FarmRecord): Result<Unit> {
        var docPath = "users/$userId/farms"
        return try {
            val uid = requireAuthorizedUser(userId)
            val trimmedName = farm.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Farm name must be between 1 and 80 characters."
            }
            val docRef = db.collection("users").document(uid).collection("farms").document()
            docPath = docRef.path
            awaitOfflineSafe(
                task = docRef.set(farm.toCreateMap(uid)),
                operationType = OperationType.CREATE,
                docPath = docPath
            )
            val nowTs = Timestamp.now()
            runCatching {
                farmCacheDao?.upsert(
                    farm.copy(id = docRef.id, userId = uid, createdAt = nowTs, updatedAt = nowTs)
                        .toCacheEntity()
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFarm(userId: String, farm: FarmRecord): Result<Unit> {
        val docPath = "users/$userId/farms/${farm.id}"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(farm.id.isNotBlank()) { "Farm ID must not be blank." }
            val trimmedName = farm.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Farm name must be between 1 and 80 characters."
            }
            val task = db.collection("users").document(uid).collection("farms").document(farm.id)
                .update(farm.toUpdateMap())
            awaitOfflineSafe(task, OperationType.UPDATE, docPath)
            runCatching {
                farmCacheDao?.upsert(
                    farm.copy(userId = uid, updatedAt = Timestamp.now()).toCacheEntity()
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitStructuredFeedback(
        userId: String,
        feedback: FeedbackSubmission,
        reason: FeedbackReason? = null
    ): Result<Unit> {
        val docId = feedback.id.takeIf { it.isNotBlank() }
            ?: "fb_${java.util.UUID.randomUUID().toString().replace("-", "").take(20)}"
        val docPath = "users/$userId/feedback/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(feedback.scanId.isNotBlank()) { "Scan ID must not be blank." }
            val helpful = !feedback.verdict.equals("NO", ignoreCase = true)
            val fbRef = db.collection("users").document(uid).collection("feedback").document(docId)
            val scanRef = db.collection("users").document(uid).collection("scans").document(feedback.scanId)
            val resolvedReason = if (!helpful) (reason?.wireName ?: feedback.reason) else null

            val batch = db.batch()
            batch.set(fbRef, feedback.copy(id = docId, userId = uid).toCreateMap(uid))
            batch.update(
                scanRef,
                mapOf<String, Any>(
                    "feedbackHelpful" to helpful,
                    "feedbackReason" to (resolvedReason ?: FieldValue.delete()),
                    "feedbackAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            awaitOfflineSafe(batch.commit(), OperationType.CREATE, docPath)
            runCatching {
                scanCacheDao?.saveFeedback(
                    scanId = feedback.scanId,
                    helpful = helpful,
                    reason = resolvedReason,
                    feedbackAtMs = System.currentTimeMillis()
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFarm(userId: String, farmId: String): Result<Unit> {
        val docPath = "users/$userId/farms/$farmId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(farmId.isNotBlank()) { "Farm ID must not be blank." }
            val task = db.collection("users").document(uid).collection("farms").document(farmId)
                .delete()
            awaitOfflineSafe(task, OperationType.DELETE, docPath)
            runCatching { farmCacheDao?.deleteById(farmId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    open suspend fun saveScan(
        userId: String,
        scan: ScanRecord,
        fullImageBase64: String? = scan.imageBase64
    ): Result<ScanRecord> {
        var docPath = "users/$userId/scans"
        return try {
            val uid = requireAuthorizedUser(userId)
            val resolvedFull = fullImageBase64?.takeIf { it.isNotBlank() && it.length <= 160_000 }
            val resolvedThumb = scan.thumbBase64?.takeIf { it.isNotBlank() && it.length <= 25_000 }
                ?: ScanImageCodec.encodeThumbnailFromBase64(resolvedFull)?.takeIf { it.length <= 25_000 }
            val cleanScan = scan.copy(thumbBase64 = resolvedThumb, imageBase64 = null)

            val docRef = db.collection("users").document(uid).collection("scans").document()
            docPath = docRef.path
            val batch = db.batch()
            batch.set(docRef, cleanScan.toCreateMap(uid))
            if (resolvedFull != null) {
                batch.set(
                    docRef.collection("media").document("main"),
                    cleanScan.toMediaCreateMap(uid, resolvedFull)
                )
            }
            awaitOfflineSafe(
                task = batch.commit(),
                operationType = OperationType.CREATE,
                docPath = docPath,
                onlineTimeoutMs = 8_000L
            )
            val nowTs = Timestamp.now()
            val saved = cleanScan.copy(
                id = docRef.id,
                userId = uid,
                createdAt = scan.createdAt ?: nowTs,
                updatedAt = nowTs
            )
            if (resolvedFull != null && appContext != null) {
                ScanImageCodec.putDiskCachedImageBase64(appContext, docRef.id, resolvedFull)
            }
            runCatching {
                scanCacheDao?.let { dao ->
                    dao.upsert(saved.toCacheEntity(isPendingEnrichment = false))
                    dao.trimToLimit(uid, 200)
                }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun linkScanToFarm(
        userId: String,
        scanId: String,
        farmId: String,
        farmName: String
    ): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(scanId.isNotBlank()) { "Scan ID must not be blank." }
            val task = db.collection("users").document(uid).collection("scans").document(scanId)
                .update(
                    mapOf(
                        "farmId" to farmId.take(128),
                        "farmName" to farmName.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            awaitOfflineSafe(task, OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markTreatmentStarted(userId: String, scanId: String): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(scanId.isNotBlank()) { "Scan ID must not be blank." }
            val task = db.collection("users").document(uid).collection("scans").document(scanId)
                .update(
                    mapOf(
                        "treatmentStartedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            awaitOfflineSafe(task, OperationType.UPDATE, docPath)
            runCatching {
                scanCacheDao?.markTreatmentStarted(scanId, System.currentTimeMillis())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    open suspend fun linkFollowUpScan(
        userId: String,
        parentScanId: String,
        followUpScanId: String
    ): Result<Unit> {
        val docPath = "users/$userId/scans/$parentScanId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(parentScanId.isNotBlank() && followUpScanId.isNotBlank()) {
                "Parent and follow-up scan IDs must not be blank."
            }
            val task = db.collection("users").document(uid).collection("scans").document(parentScanId)
                .update(
                    mapOf(
                        "lastFollowUpScanId" to followUpScanId.take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            awaitOfflineSafe(task, OperationType.UPDATE, docPath)
            runCatching {
                scanCacheDao?.linkFollowUp(parentScanId, followUpScanId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitScanFeedback(
        userId: String,
        scanId: String,
        helpful: Boolean,
        reason: FeedbackReason? = null
    ): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(scanId.isNotBlank()) { "Scan ID must not be blank." }
            val resolvedReason = if (!helpful) reason?.wireName else null
            val updates = mapOf<String, Any>(
                "feedbackHelpful" to helpful,
                "feedbackReason" to (resolvedReason ?: FieldValue.delete()),
                "feedbackAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = db.collection("users").document(uid).collection("scans").document(scanId)
                .update(updates)
            awaitOfflineSafe(task, OperationType.UPDATE, docPath)
            runCatching {
                scanCacheDao?.saveFeedback(
                    scanId = scanId,
                    helpful = helpful,
                    reason = resolvedReason,
                    feedbackAtMs = System.currentTimeMillis()
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteScan(userId: String, scanId: String): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(scanId.isNotBlank()) { "Scan ID must not be blank." }
            val scanRef = db.collection("users").document(uid).collection("scans").document(scanId)
            val batch = db.batch()
            batch.delete(scanRef.collection("media").document("main"))
            batch.delete(scanRef)
            awaitOfflineSafe(batch.commit(), OperationType.DELETE, docPath)
            runCatching { scanCacheDao?.deleteById(scanId) }
            if (appContext != null) {
                ScanImageCodec.evictDiskCachedImage(appContext, scanId)
            } else {
                ScanImageCodec.evictMemoryForScan(scanId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserFirestoreData(
        userId: String,
        maxOpsPerBatch: Int = 450
    ): Result<Unit> {
        var currentPath = "users/$userId"
        return try {
            val uid = requireAuthorizedUser(userId)
            val safeBatchSize = maxOpsPerBatch.coerceIn(1, 500)
            val userDocRef = db.collection("users").document(uid)
            val refsToDelete = mutableListOf<DocumentReference>()

            val scansSnap = userDocRef.collection("scans").get().await()
            for (scanDoc in scansSnap.documents) {
                currentPath = scanDoc.reference.path
                val mediaSnap = scanDoc.reference.collection("media").get().await()
                mediaSnap.documents.forEach { mediaDoc ->
                    refsToDelete.add(mediaDoc.reference)
                }
                refsToDelete.add(scanDoc.reference)
            }

            for (subcollection in listOf("farms", "reminders", "plans", "feedback", "consents")) {
                currentPath = "users/$uid/$subcollection"
                val subSnap = userDocRef.collection(subcollection).get().await()
                subSnap.documents.forEach { doc ->
                    refsToDelete.add(doc.reference)
                }
            }

            refsToDelete.add(userDocRef)

            refsToDelete.chunked(safeBatchSize).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                currentPath = chunk.firstOrNull()?.path ?: "users/$uid"
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun syncUserConsentIfNeeded(
        userId: String,
        termsVersion: Int,
        appVersion: String,
        languageCode: String,
        analyticsEnabled: Boolean
    ): Result<Unit> {
        val docId = termsVersion.toString()
        val docPath = "users/$userId/consents/$docId"
        return try {
            val uid = requireAuthorizedUser(userId)
            require(termsVersion in 1..999_999) { "termsVersion must be between 1 and 999999" }
            val safeLang = if (languageCode.trim().lowercase() == "en") "en" else "bn"
            val safeAppVer = appVersion.trim().ifBlank { "1.0" }.take(40)
            val consentRef = db.collection("users")
                .document(uid)
                .collection("consents")
                .document(docId)

            val existing = runCatching {
                val source = if (isOnlineProvider()) Source.SERVER else Source.DEFAULT
                consentRef.get(source).await()
            }.getOrNull()
            if (existing?.exists() == true) {
                return Result.success(Unit)
            }

            val payload = mapOf<String, Any>(
                "termsVersion" to termsVersion,
                "acceptedAt" to FieldValue.serverTimestamp(),
                "appVersion" to safeAppVer,
                "language" to safeLang,
                "analytics" to analyticsEnabled
            )
            awaitOfflineSafe(consentRef.set(payload), OperationType.CREATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
