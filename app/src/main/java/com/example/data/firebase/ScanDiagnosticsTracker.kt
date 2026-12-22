package com.example.data.firebase

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ScanImageSource(val wireLabel: String) {
    CAMERA("CAMERA"),
    GALLERY("GALLERY"),
    FOLLOW_UP("FOLLOW_UP"),
    OFFLINE_SYNC("OFFLINE_SYNC"),
    UNKNOWN("UNKNOWN")
}

enum class AiExecutionPath(val wireLabel: String) {
    TEMPLATE("TEMPLATE"),
    CLIENT("CLIENT"),
    NOT_STARTED("NOT_STARTED")
}

data class ScanDiagnosticRecord(
    val timestampMs: Long = System.currentTimeMillis(),
    val online: Boolean,
    val imageSizeBytes: Long,
    val source: ScanImageSource,
    val modelUsed: String,
    val executionPath: AiExecutionPath,
    val limitedUseTokenUsed: Boolean,
    val appCheckMode: String,
    val exceptionClass: String,
    val causeChain: List<String>,
    val localizedErrorShown: String? = null,
    val firestoreSaveError: String? = null
) {
    fun formatReport(): String = buildString {
        appendLine("Timestamp: $timestampMs")
        appendLine("Online: $online")
        appendLine("Source: ${source.wireLabel}")
        appendLine("Image Size: $imageSizeBytes bytes")
        appendLine("Model Used: ${modelUsed.ifBlank { "none" }}")
        appendLine("Path: ${executionPath.wireLabel}")
        appendLine("Limited-Use App Check Token: $limitedUseTokenUsed")
        appendLine("App Check Mode: $appCheckMode")
        appendLine("Exception Class: $exceptionClass")
        if (causeChain.isNotEmpty()) {
            appendLine("Cause Chain:")
            causeChain.forEachIndexed { idx, entry ->
                appendLine("  [$idx] $entry")
            }
        }
        if (!localizedErrorShown.isNullOrBlank()) {
            appendLine("Localized Error: $localizedErrorShown")
        }
        if (!firestoreSaveError.isNullOrBlank()) {
            appendLine("Firestore Save Error: $firestoreSaveError")
        }
    }.trim()
}

object ScanDiagnosticsTracker {
    private const val TAG = "ScanDiagnostics"
    private const val MAX_HISTORY = 10

    private val _lastError = MutableStateFlow<ScanDiagnosticRecord?>(null)
    val lastError: StateFlow<ScanDiagnosticRecord?> = _lastError.asStateFlow()

    private val lock = Any()
    private val history = ArrayDeque<ScanDiagnosticRecord>(MAX_HISTORY)

    fun extractCauseChain(throwable: Throwable?): List<String> {
        if (throwable == null) return emptyList()
        return generateSequence(throwable) { it.cause }
            .take(12)
            .map { err ->
                val cls = err.javaClass.name
                val msg = err.message?.trim()?.take(300).orEmpty()
                if (msg.isNotEmpty()) "$cls: $msg" else cls
            }
            .toList()
    }

    fun recordError(
        throwable: Throwable,
        online: Boolean,
        imageSizeBytes: Long,
        source: ScanImageSource,
        modelUsed: String,
        executionPath: AiExecutionPath,
        limitedUseTokenUsed: Boolean,
        appCheckMode: String = currentAppCheckMode.label,
        localizedErrorShown: String? = null,
        firestoreSaveError: String? = null
    ): ScanDiagnosticRecord {
        val record = ScanDiagnosticRecord(
            timestampMs = System.currentTimeMillis(),
            online = online,
            imageSizeBytes = imageSizeBytes.coerceAtLeast(0L),
            source = source,
            modelUsed = modelUsed.ifBlank { "none" },
            executionPath = executionPath,
            limitedUseTokenUsed = limitedUseTokenUsed,
            appCheckMode = appCheckMode,
            exceptionClass = throwable.javaClass.name,
            causeChain = extractCauseChain(throwable),
            localizedErrorShown = localizedErrorShown?.take(300),
            firestoreSaveError = firestoreSaveError?.take(300)
        )
        synchronized(lock) {
            if (history.size >= MAX_HISTORY) {
                history.removeFirst()
            }
            history.addLast(record)
        }
        _lastError.value = record
        runCatching {
            Log.e(TAG, "Scan failure recorded\n${record.formatReport()}", throwable)
        }
        return record
    }

    fun updateFirestoreSaveError(
        throwable: Throwable,
        online: Boolean,
        source: ScanImageSource,
        imageSizeBytes: Long
    ): ScanDiagnosticRecord {
        val saveChain = extractCauseChain(throwable).joinToString(" <- ")
        val previous = _lastError.value
        val record = if (previous != null && (System.currentTimeMillis() - previous.timestampMs) < 120_000L) {
            previous.copy(firestoreSaveError = "${throwable.javaClass.name}: $saveChain".take(300))
        } else {
            ScanDiagnosticRecord(
                timestampMs = System.currentTimeMillis(),
                online = online,
                imageSizeBytes = imageSizeBytes.coerceAtLeast(0L),
                source = source,
                modelUsed = "none",
                executionPath = AiExecutionPath.NOT_STARTED,
                limitedUseTokenUsed = true,
                appCheckMode = currentAppCheckMode.label,
                exceptionClass = throwable.javaClass.name,
                causeChain = extractCauseChain(throwable),
                firestoreSaveError = saveChain.take(300)
            )
        }
        _lastError.value = record
        runCatching {
            Log.e(TAG, "Firestore save error recorded\n${record.formatReport()}", throwable)
        }
        return record
    }

    fun getHistorySnapshot(): List<ScanDiagnosticRecord> = synchronized(lock) { history.toList() }

    fun clear() {
        synchronized(lock) { history.clear() }
        _lastError.value = null
    }
}
