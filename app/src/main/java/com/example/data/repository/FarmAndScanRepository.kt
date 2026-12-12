package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.FarmCacheDao
import com.example.data.local.ScanCacheDao
import com.example.data.local.toCacheEntity
import com.example.data.model.FarmRecord
import com.example.data.model.FeedbackReason
import com.example.data.model.ScanRecord
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class FarmAndScanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true },
    private val scanCacheDao: ScanCacheDao? = null,
    private val farmCacheDao: FarmCacheDao? = null
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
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
        docPath: String
    ) {
        task.addOnFailureListener { error ->
            handleFirestoreError(error, operationType, docPath)
        }
        val waitMillis = if (isOnlineProvider()) 2500L else 150L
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

    fun observeFarms(userId: String): Flow<List<FarmRecord>> =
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

    fun observeScans(userId: String): Flow<List<ScanRecord>> =
        db.collection("users").document(userId).collection("scans")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ScanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .onEach { scans ->
                scanCacheDao?.let { dao ->
                    runCatching {
                        dao.replaceSyncedForUser(
                            userId = userId,
                            syncedEntities = scans.filter { it.id.isNotBlank() }
                                .take(200)
                                .map { it.toCacheEntity(isPendingEnrichment = false) }
                        )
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

    suspend fun saveScan(userId: String, scan: ScanRecord): Result<ScanRecord> {
        var docPath = "users/$userId/scans"
        return try {
            val uid = requireAuthorizedUser(userId)
            val docRef = db.collection("users").document(uid).collection("scans").document()
            docPath = docRef.path
            awaitOfflineSafe(
                task = docRef.set(scan.toCreateMap(uid)),
                operationType = OperationType.CREATE,
                docPath = docPath
            )
            val nowTs = Timestamp.now()
            val saved = scan.copy(
                id = docRef.id,
                userId = uid,
                createdAt = scan.createdAt ?: nowTs,
                updatedAt = nowTs
            )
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

    suspend fun linkFollowUpScan(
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
            val task = db.collection("users").document(uid).collection("scans").document(scanId)
                .delete()
            awaitOfflineSafe(task, OperationType.DELETE, docPath)
            runCatching { scanCacheDao?.deleteById(scanId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
