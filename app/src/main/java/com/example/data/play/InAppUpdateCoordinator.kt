package com.example.data.play

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

enum class AppUpdatePromptAction {
    NONE,
    FLEXIBLE_AVAILABLE,
    IMMEDIATE_RECOMMENDED,
    COMPLETE_READY
}

data class AppUpdateSnapshot(
    val action: AppUpdatePromptAction = AppUpdatePromptAction.NONE,
    val availableVersionCode: Int? = null,
    val stalenessDays: Int? = null,
    val priority: Int = 0
)

interface AppUpdateGateway {
    suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot?
    fun launchUpdateFlow(
        updateType: Int,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean
    fun registerInstallListener(onStatusChanged: (Int) -> Unit): AutoCloseable?
    suspend fun completeUpdate(): Boolean
}

data class PlayUpdateInfoSnapshot(
    val updateAvailability: Int,
    val installStatus: Int,
    val isImmediateAllowed: Boolean,
    val isFlexibleAllowed: Boolean,
    val stalenessDays: Int?,
    val updatePriority: Int,
    val availableVersionCode: Int
)

private class PlayAppUpdateGateway(
    context: Context
) : AppUpdateGateway {
    private val manager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(context.applicationContext)
    }

    @Volatile
    private var latestRawInfo: AppUpdateInfo? = null

    override suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                manager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        latestRawInfo = info
                        if (cont.isActive) {
                            cont.resume(
                                PlayUpdateInfoSnapshot(
                                    updateAvailability = info.updateAvailability(),
                                    installStatus = info.installStatus(),
                                    isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                                    isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                                    stalenessDays = info.clientVersionStalenessDays(),
                                    updatePriority = info.updatePriority(),
                                    availableVersionCode = info.availableVersionCode()
                                )
                            )
                        }
                    }
                    .addOnFailureListener { err ->
                        Log.d(TAG, "Play in-app update check unavailable: ${err.message}")
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.d(TAG, "Play in-app update manager init skipped: ${err.message}")
                if (cont.isActive) cont.resume(null)
            }
        }

    override fun launchUpdateFlow(
        updateType: Int,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean {
        val info = latestRawInfo ?: return false
        return runCatching {
            manager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        }.onFailure { e ->
            Log.w(TAG, "Unable to start Play update flow", e)
        }.getOrDefault(false)
    }

    override fun registerInstallListener(onStatusChanged: (Int) -> Unit): AutoCloseable? {
        val listener = InstallStateUpdatedListener { state: InstallState ->
            onStatusChanged(state.installStatus())
        }
        return runCatching {
            manager.registerListener(listener)
            AutoCloseable { runCatching { manager.unregisterListener(listener) } }
        }.getOrNull()
    }

    override suspend fun completeUpdate(): Boolean =
        suspendCancellableCoroutine { cont ->
            runCatching {
                manager.completeUpdate()
                    .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(false) }
            }.onFailure {
                if (cont.isActive) cont.resume(false)
            }
        }

    companion object {
        private const val TAG = "PlayAppUpdateGateway"
    }
}

class InAppUpdateCoordinator(
    private val gateway: AppUpdateGateway
) {
    constructor(context: Context) : this(PlayAppUpdateGateway(context))

    private val _snapshot = MutableStateFlow(AppUpdateSnapshot())
    val snapshot: StateFlow<AppUpdateSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var installListenerRegistration: AutoCloseable? = null

    @Volatile
    private var dismissedVersionCode: Int? = null

    suspend fun checkForUpdates() {
        val info = gateway.fetchUpdateInfo() ?: return
        val evaluated = evaluateUpdateSnapshot(info)
        if (
            evaluated.action == AppUpdatePromptAction.FLEXIBLE_AVAILABLE &&
            dismissedVersionCode != null &&
            dismissedVersionCode == evaluated.availableVersionCode
        ) {
            return
        }
        _snapshot.value = evaluated
    }

    fun startListening() {
        if (installListenerRegistration != null) return
        installListenerRegistration = gateway.registerInstallListener { status ->
            if (status == InstallStatus.DOWNLOADED) {
                _snapshot.value = _snapshot.value.copy(
                    action = AppUpdatePromptAction.COMPLETE_READY
                )
            } else if (status == InstallStatus.INSTALLED) {
                _snapshot.value = AppUpdateSnapshot()
            }
        }
    }

    fun stopListening() {
        runCatching { installListenerRegistration?.close() }
        installListenerRegistration = null
    }

    fun startUpdateFlow(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        val type = when (_snapshot.value.action) {
            AppUpdatePromptAction.IMMEDIATE_RECOMMENDED -> AppUpdateType.IMMEDIATE
            AppUpdatePromptAction.FLEXIBLE_AVAILABLE -> AppUpdateType.FLEXIBLE
            else -> return false
        }
        return gateway.launchUpdateFlow(type, launcher)
    }

    suspend fun completeDownloadedUpdate(): Boolean {
        val ok = gateway.completeUpdate()
        if (ok) {
            _snapshot.value = AppUpdateSnapshot()
        }
        return ok
    }

    fun dismissPrompt() {
        dismissedVersionCode = _snapshot.value.availableVersionCode
        _snapshot.value = AppUpdateSnapshot()
    }

    companion object {
        const val FLEXIBLE_STALENESS_DAYS_THRESHOLD = 2
        const val IMMEDIATE_PRIORITY_THRESHOLD = 4
        const val IMMEDIATE_STALENESS_DAYS_THRESHOLD = 7

        fun evaluateUpdateSnapshot(info: PlayUpdateInfoSnapshot): AppUpdateSnapshot {
            if (info.installStatus == InstallStatus.DOWNLOADED) {
                return AppUpdateSnapshot(
                    action = AppUpdatePromptAction.COMPLETE_READY,
                    availableVersionCode = info.availableVersionCode,
                    stalenessDays = info.stalenessDays,
                    priority = info.updatePriority
                )
            }
            if (
                info.updateAvailability != UpdateAvailability.UPDATE_AVAILABLE &&
                info.updateAvailability != UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            ) {
                return AppUpdateSnapshot()
            }
            val staleness = info.stalenessDays ?: 0
            val shouldImmediate = info.isImmediateAllowed && (
                info.updatePriority >= IMMEDIATE_PRIORITY_THRESHOLD ||
                    staleness >= IMMEDIATE_STALENESS_DAYS_THRESHOLD ||
                    info.updateAvailability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                )
            if (shouldImmediate) {
                return AppUpdateSnapshot(
                    action = AppUpdatePromptAction.IMMEDIATE_RECOMMENDED,
                    availableVersionCode = info.availableVersionCode,
                    stalenessDays = info.stalenessDays,
                    priority = info.updatePriority
                )
            }
            val shouldFlexible = info.isFlexibleAllowed && (
                info.updatePriority >= 2 || staleness >= FLEXIBLE_STALENESS_DAYS_THRESHOLD
                )
            if (shouldFlexible) {
                return AppUpdateSnapshot(
                    action = AppUpdatePromptAction.FLEXIBLE_AVAILABLE,
                    availableVersionCode = info.availableVersionCode,
                    stalenessDays = info.stalenessDays,
                    priority = info.updatePriority
                )
            }
            return AppUpdateSnapshot()
        }
    }
}
