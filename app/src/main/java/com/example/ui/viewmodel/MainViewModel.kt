package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.ScanRecord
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    private val currentUserId: String
) : ViewModel() {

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

    private val _selectedCrop = MutableStateFlow(CropType.COFFEE)
    val selectedCrop: StateFlow<CropType> = _selectedCrop.asStateFlow()

    private val _selectedFarmId = MutableStateFlow<String?>(null)
    val selectedFarmId: StateFlow<String?> = _selectedFarmId.asStateFlow()

    private val _diagnosisState = MutableStateFlow<DiagnosisUiState>(DiagnosisUiState.Idle)
    val diagnosisState: StateFlow<DiagnosisUiState> = _diagnosisState.asStateFlow()

    private val _followUpState = MutableStateFlow<FollowUpUiState>(FollowUpUiState.Idle)
    val followUpState: StateFlow<FollowUpUiState> = _followUpState.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var followUpJob: Job? = null

    fun selectCrop(cropType: CropType) {
        _selectedCrop.value = cropType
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

    fun analyzeCropPhoto(
        bitmap: Bitmap,
        cropType: CropType,
        selectedFarm: FarmRecord?,
        language: AppLanguage
    ) {
        followUpJob?.cancel()
        _followUpState.value = FollowUpUiState.Idle
        _diagnosisState.value = DiagnosisUiState.Analyzing
        val strings = stringsFor(language)

        viewModelScope.launch {
            val result = aiRepository.diagnoseCropImage(
                bitmap = bitmap,
                cropType = cropType,
                language = language
            )
            result.fold(
                onSuccess = { diagnosis ->
                    val draftScan = ScanRecord(
                        userId = currentUserId,
                        cropType = cropType.wireName,
                        cropDisplayName = cropType.label(strings),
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
                    _diagnosisState.value = DiagnosisUiState.Error(
                        error.localizedMessage ?: strings.errorGeneric
                    )
                }
            )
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
