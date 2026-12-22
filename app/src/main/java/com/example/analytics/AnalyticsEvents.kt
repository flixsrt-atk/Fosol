package com.example.analytics

import android.os.Bundle
import com.google.firebase.Firebase
import com.google.firebase.analytics.analytics
import com.google.firebase.crashlytics.crashlytics
import java.io.IOException
import kotlinx.coroutines.TimeoutCancellationException

/**
 * Privacy-safe Firebase Analytics & Crashlytics instrumentation.
 *
 * Strict privacy guarantee: never logs photos, farmer notes, personal names,
 * user IDs, or exact GPS coordinates. Only coarse categorical enums, booleans,
 * and sanitized failure categories leave the device.
 */
interface AnalyticsSink {
    fun logEvent(name: String, params: Map<String, Any> = emptyMap())
    fun setCustomKey(key: String, value: String)
    fun recordNonFatal(category: String, throwable: Throwable)
}

private object FirebaseAnalyticsSink : AnalyticsSink {
    private val allowedParamKeys = setOf(
        AnalyticsEvents.PARAM_TRUST_LEVEL,
        AnalyticsEvents.PARAM_ONLINE,
        AnalyticsEvents.PARAM_REASON,
        AnalyticsEvents.PARAM_CONFIDENCE_PERCENT,
        AnalyticsEvents.PARAM_CANDIDATE_GAP,
        AnalyticsEvents.PARAM_QUALITY_STATUS,
        AnalyticsEvents.PARAM_KNOWN_IN_CATALOG,
        AnalyticsEvents.PARAM_DOWNGRADE_COUNT
    )

    override fun logEvent(name: String, params: Map<String, Any>) {
        if (!AnalyticsEvents.isCollectionEnabled) return
        runCatching {
            val bundle = Bundle()
            for ((key, value) in params) {
                if (key !in allowedParamKeys) continue
                when (value) {
                    is Boolean -> bundle.putBoolean(key, value)
                    is Long -> bundle.putLong(key, value)
                    is Int -> bundle.putLong(key, value.toLong())
                    is Double -> bundle.putDouble(key, value)
                    is String -> bundle.putString(key, value.take(64))
                }
            }
            Firebase.analytics.logEvent(name, bundle)
        }
    }

    override fun setCustomKey(key: String, value: String) {
        if (!AnalyticsEvents.isCollectionEnabled) return
        runCatching {
            Firebase.crashlytics.setCustomKey(key.take(40), value.take(64))
        }
    }

    override fun recordNonFatal(category: String, throwable: Throwable) {
        if (!AnalyticsEvents.isCollectionEnabled) return
        runCatching {
            val crashlytics = Firebase.crashlytics
            crashlytics.setCustomKey("failure_category", category.take(40))
            crashlytics.recordException(
                SanitizedDiagnosticException(
                    category = category,
                    exceptionClass = throwable.javaClass.simpleName
                )
            )
        }
    }
}

internal class SanitizedDiagnosticException(
    category: String,
    exceptionClass: String
) : RuntimeException("[$category] $exceptionClass")

object AnalyticsEvents {
    const val EVENT_SCAN_STARTED = "scan_started"
    const val EVENT_SCAN_COMPLETED = "scan_completed"
    const val EVENT_SCAN_FAILED = "scan_failed"
    const val EVENT_TREATMENT_STARTED = "treatment_started"
    const val EVENT_FOLLOWUP_ADDED = "followup_added"
    const val EVENT_REMINDER_CREATED = "reminder_created"
    const val EVENT_NEARBY_OPENED = "nearby_opened"
    const val EVENT_SHARE_CLICKED = "share_clicked"
    const val EVENT_CALL_OFFICER_CLICKED = "call_officer_clicked"
    const val EVENT_FEEDBACK_GIVEN = "feedback_given"
    const val EVENT_ONBOARDING_COMPLETED = "onboarding_completed"
    const val EVENT_TRUST_EVALUATED = "trust_evaluated"

    const val PARAM_TRUST_LEVEL = "trust_level"
    const val PARAM_ONLINE = "online"
    const val PARAM_REASON = "reason"
    const val PARAM_CONFIDENCE_PERCENT = "confidence_percent"
    const val PARAM_CANDIDATE_GAP = "candidate_gap"
    const val PARAM_QUALITY_STATUS = "quality_status"
    const val PARAM_KNOWN_IN_CATALOG = "known_in_catalog"
    const val PARAM_DOWNGRADE_COUNT = "downgrade_count"

    @Volatile
    private var sink: AnalyticsSink = FirebaseAnalyticsSink

    @Volatile
    var isCollectionEnabled: Boolean = false
        private set

    fun setCollectionEnabled(enabled: Boolean) {
        isCollectionEnabled = enabled
    }

    internal fun setSinkForTesting(testSink: AnalyticsSink?) {
        sink = testSink ?: FirebaseAnalyticsSink
    }

    fun logScanStarted() {
        sink.logEvent(EVENT_SCAN_STARTED)
    }

    fun logScanCompleted(trustLevel: String, online: Boolean) {
        val safeTrust = trustLevel.trim().lowercase().ifBlank { "unknown" }.take(32)
        sink.logEvent(
            EVENT_SCAN_COMPLETED,
            mapOf(
                PARAM_TRUST_LEVEL to safeTrust,
                PARAM_ONLINE to online
            )
        )
    }

    fun logTrustEvaluated(
        trustLevel: String,
        confidencePercent: Int,
        candidateGap: Int?,
        qualityStatus: String,
        knownInCatalog: Boolean,
        downgradeCount: Int
    ) {
        val params = mutableMapOf<String, Any>(
            PARAM_TRUST_LEVEL to trustLevel.trim().lowercase().ifBlank { "unknown" }.take(32),
            PARAM_CONFIDENCE_PERCENT to confidencePercent.coerceIn(0, 100),
            PARAM_QUALITY_STATUS to qualityStatus.trim().lowercase().take(16),
            PARAM_KNOWN_IN_CATALOG to knownInCatalog,
            PARAM_DOWNGRADE_COUNT to downgradeCount.coerceIn(0, 5)
        )
        if (candidateGap != null) {
            params[PARAM_CANDIDATE_GAP] = candidateGap.coerceIn(-100, 100)
        }
        sink.logEvent(EVENT_TRUST_EVALUATED, params)
    }

    fun logScanFailed(reason: String, throwable: Throwable? = null) {
        val safeReason = reason.trim().lowercase().ifBlank { "unknown" }.take(32)
        sink.logEvent(
            EVENT_SCAN_FAILED,
            mapOf(PARAM_REASON to safeReason)
        )
        if (throwable != null) {
            sink.recordNonFatal(safeReason, throwable)
        }
    }

    fun logTreatmentStarted() {
        sink.logEvent(EVENT_TREATMENT_STARTED)
    }

    fun logFollowUpAdded() {
        sink.logEvent(EVENT_FOLLOWUP_ADDED)
    }

    fun logReminderCreated() {
        sink.logEvent(EVENT_REMINDER_CREATED)
    }

    fun logNearbyOpened() {
        sink.logEvent(EVENT_NEARBY_OPENED)
    }

    fun logShareClicked() {
        sink.logEvent(EVENT_SHARE_CLICKED)
    }

    fun logCallOfficerClicked() {
        sink.logEvent(EVENT_CALL_OFFICER_CLICKED)
    }

    fun logFeedbackGiven() {
        sink.logEvent(EVENT_FEEDBACK_GIVEN)
    }

    fun logOnboardingCompleted() {
        sink.logEvent(EVENT_ONBOARDING_COMPLETED)
    }

    fun updateDiagnosticKeys(
        languageCode: String? = null,
        isOnline: Boolean? = null,
        appCheckMode: String? = null
    ) {
        if (!languageCode.isNullOrBlank()) {
            sink.setCustomKey("app_language", languageCode.trim().lowercase())
        }
        if (isOnline != null) {
            sink.setCustomKey("network_online", isOnline.toString())
        }
        if (!appCheckMode.isNullOrBlank()) {
            sink.setCustomKey("app_check_mode", appCheckMode.trim())
        }
    }

    fun categorizeError(throwable: Throwable?): String {
        if (throwable == null) return "unknown"
        val chain = generateSequence(throwable) { it.cause }.toList()
        for (cause in chain) {
            val name = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            when {
                cause is TimeoutCancellationException || msg.contains("timed out") || msg.contains("timeout") ->
                    return "timeout"
                msg.contains("app check") || msg.contains("appcheck") || msg.contains("attestation") ->
                    return "app_check"
                msg.contains("401") || msg.contains("unauthenticated") || msg.contains("auth") ->
                    return "auth"
                msg.contains("429") || msg.contains("quota") || msg.contains("resource_exhausted") ->
                    return "quota"
                msg.contains("503") || msg.contains("overloaded") || msg.contains("unavailable") ->
                    return "server_busy"
                cause is IOException || msg.contains("unable to resolve") || msg.contains("offline") ->
                    return "network"
                name.contains("json") ->
                    return "parse"
            }
        }
        return "unknown"
    }
}
