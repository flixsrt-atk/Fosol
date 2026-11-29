package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DiseaseGuideDao
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.local.toEntity
import com.example.data.location.LocationSnapshot
import com.example.data.location.NearbyContextReport
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropDiagnosisResult
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.FarmRecord
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.data.offline.OfflineSyncScheduler
import com.example.data.offline.PendingScanItem
import com.example.data.offline.PendingScanQueue
import com.example.data.offline.ProcessSyncLock
import com.example.data.offline.ScanImageCodec
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.ReminderRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface DiagnosisUiState {
    data object Idle : DiagnosisUiState
    data object Analyzing : DiagnosisUiState
    data class Success(
        val scan: ScanRecord,
        val savedToHistory: Boolean,
        val agronomistNote: String
    ) : DiagnosisUiState

    data class OfflineQueued(
        val cropType: CropType,
        val farmName: String?,
        val report: OfflinePreliminaryReport,
        val pendingItemId: String?,
        val savedLocally: Boolean
    ) : DiagnosisUiState

    data class Error(val message: String) : DiagnosisUiState
}

sealed interface FollowUpUiState {
    data object Idle : FollowUpUiState
    data class Streaming(val question: String, val answer: String) : FollowUpUiState
    data class Done(val question: String, val answer: String) : FollowUpUiState
    data class Error(val message: String) : FollowUpUiState
}

data class BeforeAfterUiState(
    val activeScanId: String = "",
    val originalImage: ImageBitmap? = null,
    val expectedAfterImage: ImageBitmap? = null,
    val actualAfterImage: ImageBitmap? = null,
    val recoveryProbability: Int? = null,
    val comparisonSummary: String? = null,
    val observedDifferences: List<String> = emptyList(),
    val isGeneratingExpected: Boolean = false,
    val isComparingActual: Boolean = false,
    val errorMessage: String? = null,
    val hasRemovedAfter: Boolean = false
)

class MainViewModel(
    private val repository: FarmAndScanRepository,
    private val aiRepository: CropAiRepository,
    private val networkMonitor: NetworkMonitor,
    private val offlineAnalyzer: OfflineCropAnalyzer,
    private val pendingQueue: PendingScanQueue,
    private val currentUserId: String,
    private val nearbyLocator: NearbyLocatorService? = null,
    private val notificationHelper: ScanNotificationHelper? = null,
    private val reminderRepository: ReminderRepository? = null,
    private val diseaseGuideDao: DiseaseGuideDao? = null,
    private val appContext: Context? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val pendingScans: StateFlow<List<PendingScanItem>> = pendingQueue.observePending(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val upcomingReminders: StateFlow<List<CareReminder>> =
        (reminderRepository?.observeUpcoming(currentUserId) ?: flowOf(emptyList()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val activeRemindersByScanId: StateFlow<Map<String, CareReminder>> =
        upcomingReminders.map { list ->
            list.filter { it.scanId.isNotBlank() }
                .groupBy { it.scanId }
                .mapValues { (_, items) -> items.minBy { it.triggerAtEpochMs } }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val cachedNearbyAgro: StateFlow<NearbyAgroCacheEntity?> =
        (nearbyLocator?.observeCachedNearby(currentUserId) ?: flowOf(null))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val diseaseGuides: StateFlow<List<DiseaseGuideEntry>> =
        (diseaseGuideDao?.observeAll()?.map { entities ->
            val domain = entities.map { it.toDomain() }
            domain.ifEmpty {
                withContext(Dispatchers.IO) { DiseaseKnowledgeCatalog.loadEntries(appContext) }
            }
        } ?: kotlinx.coroutines.flow.flow {
            emit(withContext(Dispatchers.IO) { DiseaseKnowledgeCatalog.loadEntries(appContext) })
        })
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val farmsState: StateFlow<UiState<List<FarmRecord>>> = repository.observeFarms(currentUserId)
        .map<List<FarmRecord>, UiState<List<FarmRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing farms", root)
            emit(UiState.Error(root.message ?: "Failed to load farms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val scansState: StateFlow<UiState<List<ScanRecord>>> = repository.observeScans(currentUserId)
        .map<List<ScanRecord>, UiState<List<ScanRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing scans", root)
            emit(UiState.Error(root.message ?: "Failed to load scan history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedCrop = MutableStateFlow(CropType.AUTO)
    val selectedCrop: StateFlow<CropType> = _selectedCrop.asStateFlow()

    private val _selectedVariety = MutableStateFlow("")
    val selectedVariety: StateFlow<String> = _selectedVariety.asStateFlow()

    private val _farmerNotes = MutableStateFlow("")
    val farmerNotes: StateFlow<String> = _farmerNotes.asStateFlow()

    private val _selectedFarmId = MutableStateFlow<String?>(null)
    val selectedFarmId: StateFlow<String?> = _selectedFarmId.asStateFlow()

    private val _followUpParentScan = MutableStateFlow<ScanRecord?>(null)
    val followUpParentScan: StateFlow<ScanRecord?> = _followUpParentScan.asStateFlow()

    private val _diagnosisState = MutableStateFlow<DiagnosisUiState>(DiagnosisUiState.Idle)
    val diagnosisState: StateFlow<DiagnosisUiState> = _diagnosisState.asStateFlow()

    private val _followUpState = MutableStateFlow<FollowUpUiState>(FollowUpUiState.Idle)
    val followUpState: StateFlow<FollowUpUiState> = _followUpState.asStateFlow()

    private val _beforeAfterState = MutableStateFlow(BeforeAfterUiState())
    val beforeAfterState: StateFlow<BeforeAfterUiState> = _beforeAfterState.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isSyncingPending = MutableStateFlow(false)
    val isSyncingPending: StateFlow<Boolean> = _isSyncingPending.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _currentLanguage = MutableStateFlow(AppLanguage.BANGLA)
    private val syncSignal = Channel<Long>(Channel.CONFLATED)
    private var knownPendingIds: Set<String> = pendingScans.value.mapTo(HashSet()) { it.id }
    private var lastOfflineBitmap: Bitmap? = null
    private var activeOriginalBitmap: Bitmap? = null
    private var activeActualAfterBitmap: Bitmap? = null
    private var analyzeJob: Job? = null
    private var followUpJob: Job? = null
    private var retrySyncJob: Job? = null
    private var beforeAfterLoadJob: Job? = null
    private var beforeAfterCompareJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { reminderRepository?.rescheduleAllActiveAlarms() }
            runCatching {
                val entries = DiseaseKnowledgeCatalog.loadEntries(appContext)
                if (entries.isNotEmpty()) {
                    diseaseGuideDao?.upsertAll(entries.map { it.toEntity() })
                }
            }
        }
        // Dedicated serialized sync worker: never drops offline -> online recovery events or enters error spin loops.
        viewModelScope.launch {
            for (settleDelayMs in syncSignal) {
                if (settleDelayMs > 0L) {
                    delay(settleDelayMs)
                }
                if (networkMonitor.refresh()) {
                    syncPendingScansInternal(_currentLanguage.value, allowAutoRetrySchedule = true)
                }
            }
        }

        // Observe connectivity transitions (including initial online start and any offline -> online recovery).
        viewModelScope.launch {
            var wasOnline = isOnline.value
            if (wasOnline) {
                syncSignal.trySend(0L)
            }
            isOnline.collect { online ->
                if (online) {
                    launch(Dispatchers.IO) {
                        runCatching { aiRepository.warmUpAppCheckIfReady() }
                    }
                    val delayMs = if (!wasOnline) 900L else 0L
                    syncSignal.trySend(delayMs)
                } else {
                    retrySyncJob?.cancel()
                }
                wasOnline = online
            }
        }

        // Trigger sync only when newly added pending items exist while online (ignore error metadata updates).
        viewModelScope.launch {
            pendingScans.collect { queue ->
                val currentIds = queue.mapTo(HashSet()) { it.id }
                val hasNewItems = currentIds.any { it !in knownPendingIds }
                knownPendingIds = currentIds
                if (hasNewItems && networkMonitor.refresh()) {
                    syncSignal.trySend(300L)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        analyzeJob?.cancel()
        retrySyncJob?.cancel()
        beforeAfterLoadJob?.cancel()
        beforeAfterCompareJob?.cancel()
        syncSignal.close()
        networkMonitor.unregister()
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
    }

    fun refreshNetworkAndSync(language: AppLanguage = _currentLanguage.value) {
        _currentLanguage.value = language
        if (networkMonitor.refresh()) {
            syncSignal.trySend(0L)
        }
    }

    fun selectCrop(cropType: CropType) {
        if (_selectedCrop.value != cropType) {
            _selectedCrop.value = cropType
            _selectedVariety.value = ""
        }
    }

    fun updateSelectedVariety(variety: String) {
        _selectedVariety.value = variety.take(100)
    }

    fun updateFarmerNotes(notes: String) {
        _farmerNotes.value = notes.take(240)
    }

    fun selectFarm(farmId: String?) {
        _selectedFarmId.value = farmId
    }

    fun resetDiagnosis() {
        analyzeJob?.cancel()
        followUpJob?.cancel()
        lastOfflineBitmap = null
        _diagnosisState.value = DiagnosisUiState.Idle
        _followUpState.value = FollowUpUiState.Idle
    }

    fun resetFollowUp() {
        followUpJob?.cancel()
        _followUpState.value = FollowUpUiState.Idle
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun clearSyncStatusMessage() {
        _syncStatusMessage.value = null
    }

    fun canScheduleExactAlarms(): Boolean = reminderRepository?.canScheduleExactAlarms() ?: true

    fun buildExactAlarmSettingsIntent() = reminderRepository?.buildExactAlarmSettingsIntent()

    fun startFollowUpScan(parentScan: ScanRecord) {
        analyzeJob?.cancel()
        followUpJob?.cancel()
        _followUpParentScan.value = parentScan
        _selectedCrop.value = parentScan.cropEnum()
        _selectedVariety.value = parentScan.cropVariety.orEmpty()
        _selectedFarmId.value = parentScan.farmId
        _farmerNotes.value = ""
        _diagnosisState.value = DiagnosisUiState.Idle
        _followUpState.value = FollowUpUiState.Idle
    }

    fun clearFollowUpParent() {
        _followUpParentScan.value = null
    }

    private fun beforeAfterScanKey(scan: ScanRecord): String =
        scan.id.takeIf { it.isNotBlank() } ?: "unsaved_${scan.cropType}_${scan.diseaseName}"

    fun syncBeforeAfterForScan(scan: ScanRecord?, linkedFollowUp: ScanRecord?) {
        if (scan == null) {
            beforeAfterLoadJob?.cancel()
            beforeAfterCompareJob?.cancel()
            activeOriginalBitmap = null
            activeActualAfterBitmap = null
            _beforeAfterState.value = BeforeAfterUiState()
            return
        }

        val scanKey = beforeAfterScanKey(scan)
        val current = _beforeAfterState.value

        if (current.activeScanId == scanKey) {
            // Preserve user's active uploaded/removed After image without resetting state.
            if (current.originalImage == null && !scan.imageBase64.isNullOrBlank()) {
                viewModelScope.launch {
                    val bmp = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
                    if (bmp != null && _beforeAfterState.value.activeScanId == scanKey) {
                        activeOriginalBitmap = bmp
                        _beforeAfterState.value = _beforeAfterState.value.copy(
                            originalImage = bmp.asImageBitmap()
                        )
                    }
                }
            }
            if (!current.hasRemovedAfter &&
                current.actualAfterImage == null &&
                !linkedFollowUp?.imageBase64.isNullOrBlank()
            ) {
                viewModelScope.launch {
                    val afterBmp = ScanImageCodec.decodeFromBase64Async(linkedFollowUp?.imageBase64)
                    if (afterBmp != null &&
                        _beforeAfterState.value.activeScanId == scanKey &&
                        !_beforeAfterState.value.hasRemovedAfter &&
                        _beforeAfterState.value.actualAfterImage == null
                    ) {
                        activeActualAfterBitmap = afterBmp
                        _beforeAfterState.value = _beforeAfterState.value.copy(
                            actualAfterImage = afterBmp.asImageBitmap(),
                            recoveryProbability = (linkedFollowUp?.recoveryProbability ?: scan.recoveryProbability)?.toInt(),
                            comparisonSummary = linkedFollowUp?.summary?.takeIf { it.isNotBlank() }
                        )
                    }
                }
            }
            return
        }

        beforeAfterLoadJob?.cancel()
        beforeAfterCompareJob?.cancel()
        activeOriginalBitmap = null
        activeActualAfterBitmap = null
        _beforeAfterState.value = BeforeAfterUiState(
            activeScanId = scanKey,
            recoveryProbability = (linkedFollowUp?.recoveryProbability ?: scan.recoveryProbability)?.toInt(),
            comparisonSummary = linkedFollowUp?.summary?.takeIf { it.isNotBlank() }
        )

        beforeAfterLoadJob = viewModelScope.launch {
            val origBmp = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
            val afterBmp = linkedFollowUp?.imageBase64?.let { ScanImageCodec.decodeFromBase64Async(it) }
            if (_beforeAfterState.value.activeScanId != scanKey) return@launch
            activeOriginalBitmap = origBmp
            activeActualAfterBitmap = afterBmp
            _beforeAfterState.value = _beforeAfterState.value.copy(
                originalImage = origBmp?.asImageBitmap(),
                actualAfterImage = afterBmp?.asImageBitmap()
            )
        }
    }

    fun uploadActualAfterPhotoFromUri(
        context: Context,
        uri: Uri,
        scan: ScanRecord,
        language: AppLanguage
    ) {
        val scanKey = beforeAfterScanKey(scan)
        val strings = stringsFor(language)
        beforeAfterCompareJob?.cancel()
        viewModelScope.launch {
            val decoded = ScanImageCodec.decodeDownsampledBitmapFromUri(context, uri, maxDimPx = 1200)
            if (decoded == null) {
                if (_beforeAfterState.value.activeScanId == scanKey || _beforeAfterState.value.activeScanId.isBlank()) {
                    _beforeAfterState.value = _beforeAfterState.value.copy(
                        activeScanId = scanKey,
                        isComparingActual = false,
                        errorMessage = strings.beforeAfterLoadError
                    )
                }
                return@launch
            }
            applyActualAfterBitmap(decoded, scan, language)
        }
    }

    fun applyActualAfterBitmap(
        bitmap: Bitmap,
        scan: ScanRecord,
        language: AppLanguage
    ) {
        val scanKey = beforeAfterScanKey(scan)
        val strings = stringsFor(language)
        beforeAfterCompareJob?.cancel()

        beforeAfterCompareJob = viewModelScope.launch {
            val afterImageBitmap = withContext(Dispatchers.Default) {
                bitmap.asImageBitmap()
            }
            activeActualAfterBitmap = bitmap
            val existingOrig = activeOriginalBitmap ?: ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
                ?.also { activeOriginalBitmap = it }
            val origImageBitmap = _beforeAfterState.value.originalImage ?: existingOrig?.asImageBitmap()

            _beforeAfterState.value = _beforeAfterState.value.copy(
                activeScanId = scanKey,
                originalImage = origImageBitmap,
                actualAfterImage = afterImageBitmap,
                hasRemovedAfter = false,
                errorMessage = null,
                observedDifferences = emptyList(),
                comparisonSummary = null
            )

            // Only run recovery probability calculation when BOTH original + actualAfter exist and device is online.
            if (existingOrig == null) {
                _beforeAfterState.value = _beforeAfterState.value.copy(
                    isComparingActual = false,
                    errorMessage = strings.beforeAfterNoOriginalHint
                )
                return@launch
            }

            if (!networkMonitor.refresh()) {
                _beforeAfterState.value = _beforeAfterState.value.copy(
                    isComparingActual = false,
                    errorMessage = strings.beforeAfterOfflineCompareHint
                )
                return@launch
            }

            _beforeAfterState.value = _beforeAfterState.value.copy(
                isComparingActual = true,
                errorMessage = null
            )

            val result = aiRepository.compareBeforeAfterImages(
                originalBitmap = existingOrig,
                actualAfterBitmap = bitmap,
                scan = scan,
                language = language
            )
            if (_beforeAfterState.value.activeScanId != scanKey ||
                _beforeAfterState.value.hasRemovedAfter
            ) {
                return@launch
            }

            result.fold(
                onSuccess = { cmp ->
                    _beforeAfterState.value = _beforeAfterState.value.copy(
                        recoveryProbability = cmp.recoveryProbability,
                        comparisonSummary = cmp.comparisonSummary,
                        observedDifferences = cmp.observedDifferences,
                        isComparingActual = false,
                        errorMessage = null
                    )
                    if (scan.id.isNotBlank()) {
                        launch(Dispatchers.IO) {
                            val encodedAfter = ScanImageCodec.encodeToBase64(bitmap)
                            val followUpStatus = when {
                                cmp.recoveryProbability >= 80 -> "HEALTHY"
                                cmp.recoveryProbability >= 50 -> "MILD"
                                else -> "SEVERE"
                            }
                            val followUpRecord = ScanRecord(
                                userId = currentUserId,
                                cropType = scan.cropType,
                                cropDisplayName = scan.cropDisplayName,
                                cropVariety = scan.cropVariety,
                                farmId = scan.farmId,
                                farmName = scan.farmName,
                                imageBase64 = encodedAfter,
                                locationLabel = scan.locationLabel,
                                latitude = scan.latitude,
                                longitude = scan.longitude,
                                diseaseName = scan.diseaseName,
                                scientificName = scan.scientificName,
                                healthStatus = followUpStatus,
                                confidencePercent = 85L,
                                recoveryProbability = cmp.recoveryProbability.toLong(),
                                parentScanId = scan.id,
                                summary = cmp.comparisonSummary,
                                symptoms = cmp.observedDifferences,
                                immediateActions = scan.immediateActions,
                                preventionTips = scan.preventionTips,
                                languageCode = language.code
                            )
                            val saved = repository.saveScan(currentUserId, followUpRecord).getOrNull()
                            if (saved != null && saved.id.isNotBlank()) {
                                repository.linkFollowUpScan(currentUserId, scan.id, saved.id)
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _beforeAfterState.value = _beforeAfterState.value.copy(
                        isComparingActual = false,
                        errorMessage = err.localizedMessage ?: strings.errorGeneric
                    )
                }
            )
        }
    }

    fun removeActualAfterPhoto(scan: ScanRecord) {
        val scanKey = beforeAfterScanKey(scan)
        beforeAfterCompareJob?.cancel()
        activeActualAfterBitmap = null
        val current = _beforeAfterState.value
        _beforeAfterState.value = current.copy(
            activeScanId = scanKey,
            actualAfterImage = null,
            hasRemovedAfter = true,
            isComparingActual = false,
            recoveryProbability = null,
            comparisonSummary = null,
            observedDifferences = emptyList(),
            errorMessage = null
        )
    }

    fun markTreatmentStarted(scan: ScanRecord, language: AppLanguage) {
        val strings = stringsFor(language)
        if (scan.id.isBlank()) return
        viewModelScope.launch {
            repository.markTreatmentStarted(currentUserId, scan.id).fold(
                onSuccess = {
                    val nowTs = Timestamp.now()
                    val currentDiag = _diagnosisState.value
                    if (currentDiag is DiagnosisUiState.Success && currentDiag.scan.id == scan.id) {
                        _diagnosisState.value = currentDiag.copy(
                            scan = currentDiag.scan.copy(treatmentStartedAt = nowTs)
                        )
                    }
                    _syncStatusMessage.value = strings.treatmentStartedSuccessMsg
                },
                onFailure = { e ->
                    _actionError.value = e.localizedMessage ?: strings.errorGeneric
                }
            )
        }
    }

    fun scheduleCareReminder(
        scan: ScanRecord,
        triggerAtEpochMs: Long,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        note: String?,
        language: AppLanguage
    ) {
        val repo = reminderRepository ?: return
        val strings = stringsFor(language)
        viewModelScope.launch {
            repo.scheduleReminderForScan(
                userId = currentUserId,
                scan = scan,
                triggerAtEpochMs = triggerAtEpochMs,
                repeatRule = repeatRule,
                customIntervalDays = customIntervalDays,
                note = note
            ).fold(
                onSuccess = {
                    _syncStatusMessage.value = strings.reminderScheduledMsg
                    if (!networkMonitor.refresh()) {
                        appContext?.let { OfflineSyncScheduler.enqueueConnectedSync(it) }
                    }
                },
                onFailure = { e ->
                    _actionError.value = e.localizedMessage ?: strings.errorGeneric
                }
            )
        }
    }

    fun scheduleCareReminderFromOffline(
        cropType: CropType,
        report: OfflinePreliminaryReport,
        farmName: String?,
        pendingItemId: String?,
        triggerAtEpochMs: Long,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        note: String?,
        language: AppLanguage
    ) {
        val strings = stringsFor(language)
        val isBn = language == AppLanguage.BANGLA
        val primary = report.primaryMatch
        val scan = ScanRecord(
            id = pendingItemId?.let { "offline_$it" } ?: "",
            userId = currentUserId,
            cropType = cropType.wireName,
            cropDisplayName = cropType.label(strings),
            cropVariety = report.cropVariety,
            farmName = farmName,
            diseaseName = primary?.let { if (isBn) it.titleBn else it.titleEn }
                ?: cropType.label(strings),
            scientificName = primary?.scientificName.orEmpty(),
            languageCode = language.code
        )
        scheduleCareReminder(
            scan = scan,
            triggerAtEpochMs = triggerAtEpochMs,
            repeatRule = repeatRule,
            customIntervalDays = customIntervalDays,
            note = note,
            language = language
        )
    }

    fun markReminderDone(reminderId: String, language: AppLanguage) {
        val repo = reminderRepository ?: return
        val strings = stringsFor(language)
        viewModelScope.launch {
            repo.markDone(reminderId, currentUserId).fold(
                onSuccess = {
                    _syncStatusMessage.value = strings.reminderDoneMsg
                    if (!networkMonitor.refresh()) {
                        appContext?.let { OfflineSyncScheduler.enqueueConnectedSync(it) }
                    }
                },
                onFailure = { e -> _actionError.value = e.localizedMessage ?: strings.errorGeneric }
            )
        }
    }

    fun snoozeReminder(reminderId: String, language: AppLanguage) {
        val repo = reminderRepository ?: return
        val strings = stringsFor(language)
        viewModelScope.launch {
            repo.snoozeOneHour(reminderId, currentUserId).fold(
                onSuccess = {
                    _syncStatusMessage.value = strings.reminderSnoozedMsg
                    if (!networkMonitor.refresh()) {
                        appContext?.let { OfflineSyncScheduler.enqueueConnectedSync(it) }
                    }
                },
                onFailure = { e -> _actionError.value = e.localizedMessage ?: strings.errorGeneric }
            )
        }
    }

    fun deleteReminder(reminderId: String, language: AppLanguage) {
        val repo = reminderRepository ?: return
        val strings = stringsFor(language)
        viewModelScope.launch {
            repo.deleteReminder(currentUserId, reminderId).fold(
                onSuccess = {
                    _syncStatusMessage.value = strings.reminderDeletedMsg
                    if (!networkMonitor.refresh()) {
                        appContext?.let { OfflineSyncScheduler.enqueueConnectedSync(it) }
                    }
                },
                onFailure = { e -> _actionError.value = e.localizedMessage ?: strings.errorGeneric }
            )
        }
    }

    fun analyzeCropPhoto(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        language: AppLanguage
    ) {
        _currentLanguage.value = language
        analyzeJob?.cancel()
        followUpJob?.cancel()
        _followUpState.value = FollowUpUiState.Idle
        _diagnosisState.value = DiagnosisUiState.Analyzing
        val strings = stringsFor(language)
        val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
        val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }
        val activeParentScan = _followUpParentScan.value

        analyzeJob = viewModelScope.launch {
            try {
                // Capture quick location snapshot (<=2.5s) & encode JPEG thumbnail concurrently.
                val (locationSnapshot, encodedImage) = coroutineScope {
                    val locDeferred = async {
                        withTimeoutOrNull(2_500L) {
                            nearbyLocator?.captureLocationSnapshot(selectedFarm?.location, language)
                        } ?: selectedFarm?.location?.trim()?.takeIf { it.isNotBlank() }?.let {
                            LocationSnapshot(locationLabel = it)
                        }
                    }
                    val encodeDeferred = async(Dispatchers.Default) {
                        runCatching { ScanImageCodec.encodeToBase64(bitmap) }.getOrNull()
                    }
                    locDeferred.await() to encodeDeferred.await()
                }

                if (!networkMonitor.refresh()) {
                    handleOfflinePreliminaryCheck(
                        bitmap = bitmap,
                        cropType = cropType,
                        cropVariety = cleanVariety,
                        farmerNotes = cleanNotes,
                        selectedFarm = selectedFarm,
                        locationSnapshot = locationSnapshot,
                        language = language,
                        parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() }
                    )
                    _followUpParentScan.value = null
                    return@launch
                }

                val quickLocationLabel = locationSnapshot?.locationLabel ?: selectedFarm?.location

                // Run Overpass agro lookup IN PARALLEL with Gemini inference so AI starts immediately.
                val (nearbyContext, result) = coroutineScope {
                    val nearbyDeferred = async {
                        withTimeoutOrNull(5_500L) {
                            nearbyLocator?.resolveNearbyContext(
                                snapshot = locationSnapshot,
                                farmLocationHint = selectedFarm?.location,
                                language = language,
                                userId = currentUserId
                            )
                        } ?: locationSnapshot?.let {
                            NearbyContextReport(
                                locationLabel = it.locationLabel,
                                latitude = it.latitude,
                                longitude = it.longitude
                            )
                        }
                    }
                    val aiDeferred = async {
                        aiRepository.diagnoseCropImage(
                            bitmap = bitmap,
                            cropType = cropType,
                            cropVariety = cleanVariety,
                            farmerNotes = cleanNotes,
                            language = language,
                            locationLabelHint = quickLocationLabel,
                            parentScan = activeParentScan
                        )
                    }
                    nearbyDeferred.await() to aiDeferred.await()
                }

                result.fold(
                    onSuccess = { diagnosis ->
                        val resolvedCrop = when {
                            diagnosis.detectedCropCategory != CropType.AUTO -> diagnosis.detectedCropCategory
                            cropType != CropType.AUTO -> cropType
                            else -> CropType.OTHER
                        }
                        val resolvedDisplayName = diagnosis.detectedCropName
                            .trim()
                            .ifBlank { resolvedCrop.label(strings) }
                        val resolvedVariety = diagnosis.detectedVariety.ifBlank { cleanVariety.orEmpty() }
                            .takeIf { it.isNotBlank() }
                        val resolvedOverview = diagnosis.plantOverview.trim().takeIf { it.isNotBlank() }
                        val parentId = activeParentScan?.id?.takeIf { it.isNotBlank() }
                        val draftScan = ScanRecord(
                            userId = currentUserId,
                            cropType = resolvedCrop.wireName,
                            cropDisplayName = resolvedDisplayName,
                            cropVariety = resolvedVariety,
                            plantOverview = resolvedOverview,
                            farmerNotes = cleanNotes,
                            farmId = selectedFarm?.id?.takeIf { it.isNotBlank() },
                            farmName = selectedFarm?.name?.takeIf { it.isNotBlank() },
                            imageBase64 = encodedImage,
                            locationLabel = nearbyContext?.locationLabel,
                            latitude = nearbyContext?.latitude,
                            longitude = nearbyContext?.longitude,
                            nearbySummary = diagnosis.nearbySolutionsAdvisory.takeIf { it.isNotBlank() },
                            nearbyAgroPlaces = nearbyContext?.nearbyAgroPlaces.orEmpty(),
                            diseaseName = diagnosis.diseaseName,
                            scientificName = diagnosis.scientificName,
                            healthStatus = diagnosis.healthStatus.wireName,
                            confidencePercent = diagnosis.confidencePercent.toLong(),
                            recoveryProbability = diagnosis.recoveryProbability?.toLong(),
                            parentScanId = parentId,
                            summary = diagnosis.summary,
                            symptoms = diagnosis.symptoms,
                            immediateActions = diagnosis.immediateActions,
                            preventionTips = diagnosis.preventionTips,
                            languageCode = language.code
                        )
                        val saveResult = repository.saveScan(currentUserId, draftScan)
                        val savedScan = saveResult.getOrNull() ?: draftScan
                        if (saveResult.isSuccess && parentId != null && savedScan.id.isNotBlank()) {
                            repository.linkFollowUpScan(currentUserId, parentId, savedScan.id)
                        }
                        _followUpParentScan.value = null
                        _diagnosisState.value = DiagnosisUiState.Success(
                            scan = savedScan,
                            savedToHistory = saveResult.isSuccess,
                            agronomistNote = diagnosis.agronomistNote
                        )
                    },
                    onFailure = { error ->
                        val currentlyOnline = networkMonitor.refresh()
                        if (!currentlyOnline || aiRepository.isLikelyNetworkError(error)) {
                            handleOfflinePreliminaryCheck(
                                bitmap = bitmap,
                                cropType = cropType,
                                cropVariety = cleanVariety,
                                farmerNotes = cleanNotes,
                                selectedFarm = selectedFarm,
                                locationSnapshot = locationSnapshot,
                                language = language,
                                parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() }
                            )
                            _followUpParentScan.value = null
                        } else {
                            _diagnosisState.value = DiagnosisUiState.Error(
                                error.localizedMessage ?: strings.errorGeneric
                            )
                        }
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during crop photo analysis", e)
                _diagnosisState.value = DiagnosisUiState.Error(
                    e.localizedMessage ?: strings.errorGeneric
                )
            }
        }
    }

    private suspend fun handleOfflinePreliminaryCheck(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        locationSnapshot: LocationSnapshot?,
        language: AppLanguage,
        parentScanId: String? = null
    ) {
        lastOfflineBitmap = bitmap
        val report = offlineAnalyzer.analyze(
            bitmap = bitmap,
            cropType = cropType,
            cropVariety = cropVariety,
            farmerNotes = farmerNotes
        )
        val queuedItem = runCatching {
            pendingQueue.enqueue(
                userId = currentUserId,
                bitmap = bitmap,
                cropType = cropType,
                cropVariety = cropVariety,
                farmerNotes = farmerNotes,
                farmId = selectedFarm?.id,
                farmName = selectedFarm?.name,
                locationLabel = locationSnapshot?.locationLabel ?: selectedFarm?.location,
                latitude = locationSnapshot?.latitude,
                longitude = locationSnapshot?.longitude,
                language = language,
                parentScanId = parentScanId
            )
        }.getOrNull()

        if (queuedItem != null) {
            appContext?.let { OfflineSyncScheduler.enqueueConnectedSync(it) }
        }

        _diagnosisState.value = DiagnosisUiState.OfflineQueued(
            cropType = cropType,
            farmName = selectedFarm?.name?.takeIf { it.isNotBlank() },
            report = report,
            pendingItemId = queuedItem?.id,
            savedLocally = queuedItem != null
        )
    }

    fun refineOfflineSymptom(profile: VisualSymptomProfile) {
        val current = _diagnosisState.value as? DiagnosisUiState.OfflineQueued ?: return
        val updatedReport = offlineAnalyzer.rematchWithProfile(current.report, profile)
        _diagnosisState.value = current.copy(report = updatedReport)
    }

    fun updateOfflineSymptomAnswers(answers: OfflineSymptomAnswers) {
        val current = _diagnosisState.value as? DiagnosisUiState.OfflineQueued ?: return
        val updatedReport = offlineAnalyzer.rematchWithAnswers(current.report, answers)
        _diagnosisState.value = current.copy(report = updatedReport)
    }

    fun applyOfflineSuggestedCrop(suggestedCrop: CropType) {
        val current = _diagnosisState.value as? DiagnosisUiState.OfflineQueued ?: return
        val bmp = lastOfflineBitmap ?: return
        _selectedCrop.value = suggestedCrop
        viewModelScope.launch {
            val updatedReport = offlineAnalyzer.analyze(
                bitmap = bmp,
                cropType = suggestedCrop,
                cropVariety = current.report.cropVariety,
                farmerNotes = current.report.farmerNotes,
                symptomAnswers = current.report.symptomAnswers
            )
            _diagnosisState.value = current.copy(
                cropType = suggestedCrop,
                report = updatedReport
            )
        }
    }

    fun syncPendingNow(language: AppLanguage) {
        _currentLanguage.value = language
        viewModelScope.launch {
            if (networkMonitor.refresh()) {
                syncPendingScansInternal(language, allowAutoRetrySchedule = true)
            }
        }
    }

    private suspend fun syncPendingScansInternal(
        fallbackLanguage: AppLanguage,
        allowAutoRetrySchedule: Boolean
    ) {
        if (!networkMonitor.refresh()) return
        var shouldScheduleRetry = false
        ProcessSyncLock.mutex.withLock {
            if (!networkMonitor.refresh()) return@withLock

            _isSyncingPending.value = true
            val syncedRecords = mutableListOf<ScanRecord>()
            try {
                // Ensure Firestore transport is active and flush any offline Farm/Scan changes first.
                repository.resumeNetworkSync()

                val knownFarms = (farmsState.value as? UiState.Success)?.data.orEmpty()
                val knownScans = (scansState.value as? UiState.Success)?.data.orEmpty()
                val items = pendingScans.value
                for (item in items) {
                    if (!networkMonitor.refresh()) break
                    val bitmap = pendingQueue.loadBitmap(item.imagePath)
                    if (bitmap == null) {
                        pendingQueue.remove(item.id)
                        continue
                    }
                    val itemLang = AppLanguage.fromCode(item.languageCode)
                    val strings = stringsFor(itemLang)
                    val farmHint = knownFarms.firstOrNull { it.id == item.farmId }?.location ?: item.locationLabel
                    val itemParentScan = item.parentScanId?.let { pId ->
                        knownScans.firstOrNull { it.id == pId }
                    }
                    val itemSnapshot = LocationSnapshot(
                        latitude = item.latitude,
                        longitude = item.longitude,
                        locationLabel = item.locationLabel
                    )
                    val nearbyContext = withTimeoutOrNull(9_000L) {
                        nearbyLocator?.resolveNearbyContext(
                            snapshot = itemSnapshot,
                            farmLocationHint = farmHint,
                            language = itemLang,
                            userId = currentUserId
                        )
                    } ?: NearbyContextReport(
                        locationLabel = item.locationLabel ?: farmHint,
                        latitude = item.latitude,
                        longitude = item.longitude
                    )
                    val encodedImage = withContext(Dispatchers.Default) {
                        ScanImageCodec.encodeToBase64(bitmap)
                    }
                    val result = diagnoseWithTransientRetry(
                        bitmap = bitmap,
                        cropType = item.cropType,
                        cropVariety = item.cropVariety,
                        farmerNotes = item.farmerNotes,
                        language = itemLang,
                        nearbyContext = nearbyContext,
                        parentScan = itemParentScan
                    )
                    result.fold(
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
                            val draftScan = ScanRecord(
                                userId = currentUserId,
                                cropType = resolvedCrop.wireName,
                                cropDisplayName = resolvedDisplayName,
                                cropVariety = resolvedVariety,
                                plantOverview = resolvedOverview,
                                farmerNotes = item.farmerNotes,
                                farmId = item.farmId,
                                farmName = item.farmName,
                                imageBase64 = encodedImage,
                                locationLabel = nearbyContext.locationLabel,
                                latitude = nearbyContext.latitude,
                                longitude = nearbyContext.longitude,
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
                                languageCode = itemLang.code
                            )
                            val saveResult = repository.saveScan(currentUserId, draftScan)
                            if (saveResult.isSuccess) {
                                val savedScan = saveResult.getOrNull() ?: draftScan
                                if (!item.parentScanId.isNullOrBlank() && savedScan.id.isNotBlank()) {
                                    repository.linkFollowUpScan(currentUserId, item.parentScanId, savedScan.id)
                                }
                                pendingQueue.remove(item.id)
                                syncedRecords.add(savedScan)
                                val currentDiag = _diagnosisState.value
                                if (currentDiag is DiagnosisUiState.OfflineQueued &&
                                    currentDiag.pendingItemId == item.id
                                ) {
                                    _diagnosisState.value = DiagnosisUiState.Success(
                                        scan = savedScan,
                                        savedToHistory = true,
                                        agronomistNote = diagnosis.agronomistNote
                                    )
                                }
                            } else {
                                pendingQueue.updateError(item.id, saveResult.exceptionOrNull()?.message)
                                shouldScheduleRetry = true
                            }
                        },
                        onFailure = { error ->
                            pendingQueue.updateError(item.id, error.localizedMessage)
                            networkMonitor.refresh()
                            shouldScheduleRetry = true
                        }
                    )
                }

                runCatching { reminderRepository?.syncWithFirestore(currentUserId) }

                if (syncedRecords.isNotEmpty()) {
                    repository.resumeNetworkSync()
                    val msgTemplate = stringsFor(fallbackLanguage).pendingSyncSuccessMsg
                    _syncStatusMessage.value = String.format(msgTemplate, syncedRecords.size)
                    notificationHelper?.notifySyncedResults(syncedRecords, fallbackLanguage)
                }
            } finally {
                _isSyncingPending.value = false
            }
        }

        if (allowAutoRetrySchedule && shouldScheduleRetry && pendingScans.value.isNotEmpty() && networkMonitor.refresh()) {
            retrySyncJob?.cancel()
            retrySyncJob = viewModelScope.launch {
                delay(15_000L)
                if (networkMonitor.refresh() && pendingScans.value.isNotEmpty()) {
                    syncSignal.trySend(0L)
                }
            }
        } else if (pendingScans.value.isEmpty()) {
            retrySyncJob?.cancel()
        }
    }

    private suspend fun diagnoseWithTransientRetry(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        language: AppLanguage,
        nearbyContext: NearbyContextReport? = null,
        parentScan: ScanRecord? = null
    ): Result<CropDiagnosisResult> {
        val first = aiRepository.diagnoseCropImage(
            bitmap = bitmap,
            cropType = cropType,
            cropVariety = cropVariety,
            farmerNotes = farmerNotes,
            language = language,
            nearbyContext = nearbyContext,
            parentScan = parentScan
        )
        if (first.isSuccess) return first

        val err = first.exceptionOrNull()
        if (err != null && aiRepository.isLikelyNetworkError(err) && networkMonitor.refresh()) {
            delay(1800L)
            if (networkMonitor.refresh()) {
                return aiRepository.diagnoseCropImage(
                    bitmap = bitmap,
                    cropType = cropType,
                    cropVariety = cropVariety,
                    farmerNotes = farmerNotes,
                    language = language,
                    nearbyContext = nearbyContext,
                    parentScan = parentScan
                )
            }
        }
        return first
    }

    fun askFollowUp(scan: ScanRecord, question: String, language: AppLanguage) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) return
        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            _followUpState.value = FollowUpUiState.Streaming(cleanQuestion, "")
            var latestAnswer = ""
            try {
                aiRepository.askAgronomistStream(scan, cleanQuestion, language)
                    .collect { partial ->
                        latestAnswer = partial
                        _followUpState.value = FollowUpUiState.Streaming(cleanQuestion, partial)
                    }
                if (latestAnswer.isNotBlank()) {
                    _followUpState.value = FollowUpUiState.Done(cleanQuestion, latestAnswer)
                } else {
                    _followUpState.value = FollowUpUiState.Error(stringsFor(language).errorGeneric)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Follow-up stream failed", e)
                _followUpState.value = FollowUpUiState.Error(
                    e.localizedMessage ?: stringsFor(language).errorGeneric
                )
            }
        }
    }

    fun saveFarm(
        existingId: String?,
        name: String,
        location: String,
        primaryCrop: CropType,
        plotCount: Int,
        notes: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val record = FarmRecord(
                id = existingId.orEmpty(),
                userId = currentUserId,
                name = name.trim(),
                location = location.trim(),
                primaryCrop = primaryCrop.wireName,
                plotCount = plotCount.toLong().coerceIn(1L, 100L),
                notes = notes.trim()
            )
            val result = if (existingId.isNullOrBlank()) {
                repository.addFarm(currentUserId, record)
            } else {
                repository.updateFarm(currentUserId, record)
            }
            result.fold(
                onSuccess = { onComplete() },
                onFailure = { e -> _actionError.value = e.localizedMessage }
            )
        }
    }

    fun deleteFarm(farmId: String) {
        viewModelScope.launch {
            repository.deleteFarm(currentUserId, farmId).onFailure { e ->
                _actionError.value = e.localizedMessage
            }
        }
    }

    fun deleteScan(scanId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteScan(currentUserId, scanId).fold(
                onSuccess = { onDeleted() },
                onFailure = { e -> _actionError.value = e.localizedMessage }
            )
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
