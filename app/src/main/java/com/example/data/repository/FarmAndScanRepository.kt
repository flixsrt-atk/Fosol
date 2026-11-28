package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FarmRecord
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class FarmAndScanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true }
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

    fun observeScans(userId: String): Flow<List<ScanRecord>> =
        db.collection("users").document(userId).collection("scans")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ScanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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
            Result.success(scan.copy(id = docRef.id, userId = uid))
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
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
