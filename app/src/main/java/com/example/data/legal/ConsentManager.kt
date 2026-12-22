package com.example.data.legal

import android.content.Context
import android.util.Log
import com.example.analytics.AnalyticsEvents
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.analytics
import com.google.firebase.crashlytics.crashlytics

/**
 * Pure consent state model and state-machine evaluator (Part D).
 * Bump [CURRENT_TERMS_VERSION] whenever material legal terms or data practices change
 * so every user (including signed-in users) must review and re-accept before using the app.
 */
object ConsentVersions {
    const val CURRENT_TERMS_VERSION: Int = 2
}

data class ConsentState(
    val termsVersion: Int = 0,
    val acceptedAtEpochMs: Long = 0L,
    val analyticsEnabled: Boolean = false
) {
    fun isAcceptedForVersion(requiredVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION): Boolean =
        termsVersion >= requiredVersion && acceptedAtEpochMs > 0L

    fun needsConsent(requiredVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION): Boolean =
        !isAcceptedForVersion(requiredVersion)
}

sealed interface ConsentGateDecision {
    data object Loading : ConsentGateDecision
    data class RequireConsent(
        val previousState: ConsentState,
        val requiredVersion: Int
    ) : ConsentGateDecision

    data class Accepted(
        val state: ConsentState
    ) : ConsentGateDecision
}

object ConsentStateMachine {
    fun evaluate(
        loadedState: ConsentState?,
        requiredVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION
    ): ConsentGateDecision {
        if (loadedState == null) return ConsentGateDecision.Loading
        return if (loadedState.isAcceptedForVersion(requiredVersion)) {
            ConsentGateDecision.Accepted(loadedState)
        } else {
            ConsentGateDecision.RequireConsent(
                previousState = loadedState,
                requiredVersion = requiredVersion
            )
        }
    }
}

interface TelemetryCollectionBackend {
    fun setAnalyticsEnabled(context: Context, enabled: Boolean)
    fun setCrashlyticsEnabled(context: Context, enabled: Boolean)
}

private object FirebaseTelemetryCollectionBackend : TelemetryCollectionBackend {
    private const val TAG = "ConsentTelemetry"

    override fun setAnalyticsEnabled(context: Context, enabled: Boolean) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        runCatching {
            Firebase.analytics.setAnalyticsCollectionEnabled(enabled)
        }.onFailure { err ->
            Log.w(TAG, "Failed updating Firebase Analytics collection flag", err)
        }
    }

    override fun setCrashlyticsEnabled(context: Context, enabled: Boolean) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        runCatching {
            Firebase.crashlytics.isCrashlyticsCollectionEnabled = enabled
        }.onFailure { err ->
            Log.w(TAG, "Failed updating Crashlytics collection flag", err)
        }
    }
}

/**
 * Controls Analytics & Crashlytics collection strictly based on ConsentState.
 * When consent has never been granted (or analytics has never been enabled in this process),
 * manifest defaults (`false`) keep both SDKs disabled without triggering SDK initialization.
 */
object ConsentTelemetryController {
    @Volatile
    private var backend: TelemetryCollectionBackend = FirebaseTelemetryCollectionBackend

    @Volatile
    private var activatedInProcess: Boolean = false

    internal fun setBackendForTesting(testBackend: TelemetryCollectionBackend?) {
        backend = testBackend ?: FirebaseTelemetryCollectionBackend
        activatedInProcess = false
    }

    fun sync(
        context: Context,
        state: ConsentState?,
        requiredVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION
    ): Boolean {
        val effectiveEnabled = state != null &&
            state.isAcceptedForVersion(requiredVersion) &&
            state.analyticsEnabled

        AnalyticsEvents.setCollectionEnabled(effectiveEnabled)

        if (effectiveEnabled) {
            activatedInProcess = true
            backend.setAnalyticsEnabled(context, true)
            backend.setCrashlyticsEnabled(context, true)
        } else if (activatedInProcess) {
            backend.setAnalyticsEnabled(context, false)
            backend.setCrashlyticsEnabled(context, false)
        }
        return effectiveEnabled
    }
}
