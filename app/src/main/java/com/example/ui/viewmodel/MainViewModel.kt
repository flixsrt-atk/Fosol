package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.ScanRecord
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.PendingScanItem
import com.example.data.offline.PendingScanQueue
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

class MainViewModel(
    private val repository: FarmAndScanRepository,
    private val aiRepository: CropAiRepository,
    private val networkMonitor: NetworkMonitor,
    private val offlineAnalyzer: OfflineCropAnalyzer,
    private val pendingQueue: PendingScanQueue,
    private val currentUserId: String
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val pendingScans: StateFlow<List<PendingScanItem>> = pendingQueue.observePending(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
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

    private val _diagnosisState = MutableStateFlow<DiagnosisUiState>(DiagnosisUiState.Idle)
    val diagnosisState: StateFlow<DiagnosisUiState> = _diagnosisState.asStateFlow()

    private val _followUpState = MutableStateFlow<FollowUpUiState>(FollowUpUiState.Idle)
    val followUpState: StateFlow<FollowUpUiState> = _followUpState.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isSyncingPending = MutableStateFlow(false)
    val isSyncingPending: StateFlow<Boolean> = _isSyncingPending.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _currentLanguage = MutableStateFlow(AppLanguage.BANGLA)
    private val syncMutex = Mutex()
    private var followUpJob: Job? = null

    init {
        viewModelScope.launch {
            combine(isOnline, pendingScans) { online, queue -> online to queue }
                .collect { (online, queue) ->
                    if (online && queue.isNotEmpty() && !syncMutex.isLocked) {
                        syncPendingScansInternal(_currentLanguage.value)
                    }
                }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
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
        followUpJob?.cancel()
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

    fun analyzeCropPhoto(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        language: AppLanguage
    ) {
        _currentLanguage.value = language
        followUpJob?.cancel()
        _followUpState.value = FollowUpUiState.Idle
        _diagnosisState.value = DiagnosisUiState.Analyzing
        val strings = stringsFor(language)
        val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
        val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }

        viewModelScope.launch {
            if (!networkMonitor.checkCurrentlyOnline()) {
                handleOfflinePreliminaryCheck(
                    bitmap = bitmap,
                    cropType = cropType,
                    cropVariety = cleanVariety,
                    farmerNotes = cleanNotes,
                    selectedFarm = selectedFarm,
                    language = language
                )
                return@launch
            }

            val result = aiRepository.diagnoseCropImage(
                bitmap = bitmap,
                cropType = cropType,
                cropVariety = cleanVariety,
                farmerNotes = cleanNotes,
                language = language
            )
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
                    val draftScan = ScanRecord(
                        userId = currentUserId,
                        cropType = resolvedCrop.wireName,
                        cropDisplayName = resolvedDisplayName,
                        cropVariety = resolvedVariety,
                        plantOverview = resolvedOverview,
                        farmerNotes = cleanNotes,
                        farmId = selectedFarm?.id?.takeIf { it.isNotBlank() },
                        farmName = selectedFarm?.name?.takeIf { it.isNotBlank() },
                        diseaseName = diagnosis.diseaseName,
                        scientificName = diagnosis.scientificName,
                        healthStatus = diagnosis.healthStatus.wireName,
                        confidencePercent = diagnosis.confidencePercent.toLong(),
                        summary = diagnosis.summary,
                        symptoms = diagnosis.symptoms,
                        immediateActions = diagnosis.immediateActions,
                        preventionTips = diagnosis.preventionTips,
                        languageCode = language.code
                    )
                    val saveResult = repository.saveScan(currentUserId, draftScan)
                    val savedScan = saveResult.getOrNull() ?: draftScan
                    _diagnosisState.value = DiagnosisUiState.Success(
                        scan = savedScan,
                        savedToHistory = saveResult.isSuccess,
                        agronomistNote = diagnosis.agronomistNote
                    )
                },
                onFailure = { error ->
                    if (!networkMonitor.checkCurrentlyOnline() || aiRepository.isLikelyNetworkError(error)) {
                        handleOfflinePreliminaryCheck(
                            bitmap = bitmap,
                            cropType = cropType,
                            cropVariety = cleanVariety,
                            farmerNotes = cleanNotes,
                            selectedFarm = selectedFarm,
                            language = language
                        )
                    } else {
                        _diagnosisState.value = DiagnosisUiState.Error(
                            error.localizedMessage ?: strings.errorGeneric
                        )
                    }
                }
            )
        }
    }

    private suspend fun handleOfflinePreliminaryCheck(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        language: AppLanguage
    ) {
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
                language = language
            )
        }.getOrNull()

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

    fun syncPendingNow(language: AppLanguage) {
        _currentLanguage.value = language
        viewModelScope.launch {
            syncPendingScansInternal(language)
        }
    }

    private suspend fun syncPendingScansInternal(fallbackLanguage: AppLanguage) {
        if (!networkMonitor.checkCurrentlyOnline()) return
        syncMutex.withLock {
            val items = pendingScans.value
            if (items.isEmpty()) return@withLock

            _isSyncingPending.value = true
            var syncedCount = 0
            try {
                for (item in items) {
                    if (!networkMonitor.checkCurrentlyOnline()) break
                    val bitmap = pendingQueue.loadBitmap(item.imagePath)
                    if (bitmap == null) {
                        pendingQueue.remove(item.id)
                        continue
                    }
                    val itemLang = AppLanguage.fromCode(item.languageCode)
                    val strings = stringsFor(itemLang)
                    val result = aiRepository.diagnoseCropImage(
                        bitmap = bitmap,
                        cropType = item.cropType,
                        cropVariety = item.cropVariety,
                        farmerNotes = item.farmerNotes,
                        language = itemLang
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
                                diseaseName = diagnosis.diseaseName,
                                scientificName = diagnosis.scientificName,
                                healthStatus = diagnosis.healthStatus.wireName,
                                confidencePercent = diagnosis.confidencePercent.toLong(),
                                summary = diagnosis.summary,
                                symptoms = diagnosis.symptoms,
                                immediateActions = diagnosis.immediateActions,
                                preventionTips = diagnosis.preventionTips,
                                languageCode = itemLang.code
                            )
                            val saveResult = repository.saveScan(currentUserId, draftScan)
                            if (saveResult.isSuccess) {
                                pendingQueue.remove(item.id)
                                syncedCount++
                            } else {
                                pendingQueue.updateError(item.id, saveResult.exceptionOrNull()?.message)
                            }
                        },
                        onFailure = { error ->
                            pendingQueue.updateError(item.id, error.localizedMessage)
                        }
                    )
                }
                if (syncedCount > 0) {
                    val msgTemplate = stringsFor(fallbackLanguage).pendingSyncSuccessMsg
                    _syncStatusMessage.value = String.format(msgTemplate, syncedCount)
                }
            } finally {
                _isSyncingPending.value = false
            }
        }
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
