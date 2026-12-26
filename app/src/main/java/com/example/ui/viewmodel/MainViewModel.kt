package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.analytics.AnalyticsEvents
import com.example.data.firebase.ScanDiagnosticsTracker
import com.example.data.firebase.ScanImageSource
import com.example.data.firebase.currentAppCheckMode
import com.example.data.legal.ConsentState
import com.example.data.legal.ConsentTelemetryController
import com.example.data.legal.ConsentVersions
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.work.WorkManager
import com.example.data.feed.AgriFeedRepository
import com.example.data.feed.AgriFeedUiState
import com.example.data.feed.FeedCategory
import com.example.data.local.DiseaseGuideDao
import com.example.data.local.FarmWeatherCacheDao
import com.example.data.local.FarmWeatherCacheEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.local.toEntity
import com.example.data.location.LocationIssueReason
import com.example.data.location.LocationPrivacy
import com.example.data.location.LocationSnapshot
import com.example.data.location.NearbyContextReport
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropDiagnosisResult
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.FarmRecord
import com.example.data.model.FeedbackReason
import com.example.data.model.FeedbackSubmission
import com.example.data.model.GrowthStage
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.TranslatedScanContent
import com.example.data.model.TreatmentPlan
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.offline.ImageQualityAnalyzer
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.OfflineDiagnosisDemoMapper
import com.example.data.offline.OfflinePlantDecision
import com.example.data.offline.OfflinePlantDetector
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.data.offline.OfflineSyncScheduler
import com.example.data.offline.PendingScanItem
import com.example.data.offline.PendingScanQueue
import com.example.data.offline.PerceptualPhotoHash
import com.example.data.offline.ProcessSyncLock
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.ScanImageCodec
import com.example.data.offline.ScanPhotoDecodeResult
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.LanguageRepository
import com.example.data.repository.PlantCheckResult
import com.example.data.repository.ReminderRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.TreatmentPlanRepository
import com.example.data.units.AreaUnit
import com.example.data.units.LocalUnitSettings
import com.example.data.weather.WeatherAlertWorker
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.example.ui.auth.reauthenticateGoogleUser
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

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
        val agronomistNote: String,
        val saveErrorMessage: String? = null,
        val isRetryingSave: Boolean = false
    ) : DiagnosisUiState

    data class OfflineQueued(
        val cropType: CropType,
        val farmName: String?,
        val report: OfflinePreliminaryReport,
        val pendingItemId: String?,
        val savedLocally: Boolean,
        val isAutoFallbackFromOnline: Boolean = false
    ) : DiagnosisUiState

    data class Error(
        val message: String,
        val requiresReauth: Boolean = false
    ) : DiagnosisUiState
}

sealed interface FollowUpUiState {
    data object Idle : FollowUpUiState
    data class Streaming(val question: String, val answer: String) : FollowUpUiState
    data class Done(val question: String, val answer: String) : FollowUpUiState
    data class Error(
        val message: String,
        val requiresReauth: Boolean = false
    ) : FollowUpUiState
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
    val requiresReauth: Boolean = false,
    val hasRemovedAfter: Boolean = false
)

data class NearbyPlacesUiState(
    val places: List<NearbyPlace> = emptyList(),
    val selectedTypeFilter: PlaceType? = null,
    val radiusKm: Int = 5,
    val selectedPlace: NearbyPlace? = null,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null,
    val locationLabel: String? = null,
    val isLoading: Boolean = false,
    val isApproximateLocation: Boolean = false,
    val fromOfflineCache: Boolean = false,
    val usingFallbackOffices: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isSystemLocationEnabled: Boolean = true,
    val isApproximatePermissionOnly: Boolean = false,
    val locationIssue: LocationIssueReason = LocationIssueReason.NONE,
    val errorMessage: String? = null
) {
    val filteredPlaces: List<NearbyPlace>
        get() = if (selectedTypeFilter == null) {
            places
        } else {
            places.filter { it.type == selectedTypeFilter }
        }
}

data class WeatherUiState(
    val isLoading: Boolean = false,
    val report: WeatherReport? = null,
    val errorMessage: String? = null
)

sealed interface AccountDeletionUiState {
    data object Idle : AccountDeletionUiState
    data object Confirming : AccountDeletionUiState
    data class InProgress(val stepMessage: String) : AccountDeletionUiState
    data class Error(val message: String) : AccountDeletionUiState
}

data class DuplicateScanPrompt(
    val matchedScan: ScanRecord,
    val bitmap: Bitmap,
    val cropType: CropType,
    val cropVariety: String?,
    val farmerNotes: String?,
    val selectedFarm: FarmRecord?,
    val distanceBits: Int,
    val imageSource: ScanImageSource = ScanImageSource.UNKNOWN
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
    private val appContext: Context? = null,
    private val languageRepository: LanguageRepository? = null,
    private val remoteConfigRepository: RemoteConfigRepository = RemoteConfigRepository.shared(),
    private val weatherRepository: WeatherRepository? = WeatherRepository(),
    private val treatmentPlanRepository: TreatmentPlanRepository? = null,
    private val farmWeatherCacheDao: FarmWeatherCacheDao? = null,
    private val forceOfflineCropDiagnosisDemo: Boolean = false
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val fallbackDailyScanCount = MutableStateFlow(0)
    val dailyScanCount: StateFlow<Int> =
        (languageRepository?.dailyScanCountFlow ?: fallbackDailyScanCount)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = 0
            )

    private val fallbackOnboardingCompleted = MutableStateFlow(true)
    val onboardingCompleted: StateFlow<Boolean?> =
        (languageRepository?.onboardingCompletedFlow?.map<Boolean, Boolean?> { it } ?: fallbackOnboardingCompleted)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = if (languageRepository == null) true else null
            )

    private val fallbackConsentState = MutableStateFlow<ConsentState?>(null)
    val consentState: StateFlow<ConsentState?> =
        (languageRepository?.consentStateFlow?.map<ConsentState, ConsentState?> { it } ?: fallbackConsentState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null
            )

    private val fallbackDistrictUpazila = MutableStateFlow("")
    val userDistrictUpazila: StateFlow<String> =
        (languageRepository?.userDistrictUpazilaFlow ?: fallbackDistrictUpazila)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ""
            )

    private val fallbackPreferredCrops = MutableStateFlow<Set<String>>(emptySet())
    val userPreferredCrops: StateFlow<Set<String>> =
        (languageRepository?.userPreferredCropsFlow ?: fallbackPreferredCrops)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    private val fallbackCameraRationaleShown = MutableStateFlow(false)
    val cameraRationaleShown: StateFlow<Boolean> =
        (languageRepository?.cameraRationaleShownFlow ?: fallbackCameraRationaleShown)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = false
            )

    private val fallbackNotificationRationaleShown = MutableStateFlow(false)
    val notificationRationaleShown: StateFlow<Boolean> =
        (languageRepository?.notificationRationaleShownFlow ?: fallbackNotificationRationaleShown)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = false
            )

    private val checkedStepsFlows = ConcurrentHashMap<String, StateFlow<Set<Int>>>()
    private val fallbackCheckedStepsByScan = ConcurrentHashMap<String, MutableStateFlow<Set<Int>>>()
    private val retryTrigger = MutableStateFlow(0)
    private val activeSessionCancelled = MutableStateFlow(false)

    @Volatile
    private var isUserOnScanScreen: Boolean = true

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

    val allReminders: StateFlow<List<CareReminder>> =
        (reminderRepository?.observeAllReminders(currentUserId) ?: flowOf(emptyList()))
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

    val activePlans: StateFlow<List<TreatmentPlan>> =
        (treatmentPlanRepository?.observePlans(currentUserId) ?: flowOf(emptyList()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val activePlansByScanId: StateFlow<Map<String, TreatmentPlan>> =
        activePlans.map { list ->
            list.filter { it.scanId.isNotBlank() }
                .associateBy { it.scanId }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val farmWeatherCacheByFarmId: StateFlow<Map<String, FarmWeatherCacheEntity>> =
        (farmWeatherCacheDao?.observeForUser(currentUserId)?.map { list ->
            list.associateBy { it.farmId }
        } ?: flowOf(emptyMap()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    private val fallbackLocalUnitSettings = MutableStateFlow(LocalUnitSettings())
    val localUnitSettings: StateFlow<LocalUnitSettings> =
        (languageRepository?.localUnitSettingsFlow ?: fallbackLocalUnitSettings)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = LocalUnitSettings()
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val farmsState: StateFlow<UiState<List<FarmRecord>>> = combine(retryTrigger, activeSessionCancelled) { r, c ->
        r to c
    }
        .flatMapLatest { (_, cancelled) ->
            if (cancelled) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeFarms(currentUserId)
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
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val scansState: StateFlow<UiState<List<ScanRecord>>> = combine(retryTrigger, activeSessionCancelled) { r, c ->
        r to c
    }
        .flatMapLatest { (_, cancelled) ->
            if (cancelled) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeScans(currentUserId)
                    .map<List<ScanRecord>, UiState<List<ScanRecord>>> { scans ->
                        val (nonPlantScans, plantScans) = scans.partition { it.isNonPlant() }
                        nonPlantScans.forEach { bad ->
                            val badId = bad.id
                            if (badId.isNotBlank() && autoDeletedNonPlantScanIds.add(badId)) {
                                viewModelScope.launch(Dispatchers.IO) {
                                    runCatching { repository.deleteScan(currentUserId, badId) }
                                }
                            }
                        }
                        UiState.Success(plantScans)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing scans", root)
                        emit(UiState.Error(root.message ?: "Failed to load scan history"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val autoDeletedNonPlantScanIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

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
    private val _historySelectedScan = MutableStateFlow<ScanRecord?>(null)
    val historySelectedScan: StateFlow<ScanRecord?> = _historySelectedScan.asStateFlow()

    private val _isTranslatingResult = MutableStateFlow(false)
    val isTranslatingResult: StateFlow<Boolean> = _isTranslatingResult.asStateFlow()

    private val _nearbyUiState = MutableStateFlow(
        run {
            val hasPerm = nearbyLocator?.hasLocationPermission() ?: false
            val approxOnly = nearbyLocator?.isApproximateLocationOnly() ?: false
            val sysLocOn = nearbyLocator?.isSystemLocationEnabled() ?: true
            val initialIssue = when {
                !hasPerm -> LocationIssueReason.PERMISSION_DENIED
                !sysLocOn -> LocationIssueReason.SYSTEM_LOCATION_OFF
                approxOnly -> LocationIssueReason.APPROXIMATE_PERMISSION_ONLY
                else -> LocationIssueReason.NONE
            }
            NearbyPlacesUiState(
                hasLocationPermission = hasPerm,
                isSystemLocationEnabled = sysLocOn,
                isApproximatePermissionOnly = approxOnly,
                isApproximateLocation = approxOnly || !sysLocOn,
                locationIssue = initialIssue
            )
        }
    )
    val nearbyUiState: StateFlow<NearbyPlacesUiState> = _nearbyUiState.asStateFlow()

    private val _weatherUiState = MutableStateFlow(WeatherUiState())
    val weatherUiState: StateFlow<WeatherUiState> = _weatherUiState.asStateFlow()

    private val agriFeedRepository = AgriFeedRepository(context = appContext)
    private val _agriFeedUiState = MutableStateFlow(AgriFeedUiState())
    val agriFeedUiState: StateFlow<AgriFeedUiState> = _agriFeedUiState.asStateFlow()

    private val fallbackNotificationsUnifiedEnabled = MutableStateFlow(false)
    val notificationsUnifiedEnabled: StateFlow<Boolean> =
        (languageRepository?.notificationsUnifiedEnabledFlow ?: fallbackNotificationsUnifiedEnabled)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = false
            )

    private var feedLoadJob: Job? = null

    private val _accountDeletionState = MutableStateFlow<AccountDeletionUiState>(AccountDeletionUiState.Idle)
    val accountDeletionState: StateFlow<AccountDeletionUiState> = _accountDeletionState.asStateFlow()

    private val _duplicateScanPrompt = MutableStateFlow<DuplicateScanPrompt?>(null)
    val duplicateScanPrompt: StateFlow<DuplicateScanPrompt?> = _duplicateScanPrompt.asStateFlow()

    private val _historyPageScans = MutableStateFlow<List<ScanRecord>?>(null)
    val historyPageScans: StateFlow<List<ScanRecord>?> = _historyPageScans.asStateFlow()
    private val _historyHasMore = MutableStateFlow(false)
    val historyHasMore: StateFlow<Boolean> = _historyHasMore.asStateFlow()
    private val _historyIsLoadingMore = MutableStateFlow(false)
    val historyIsLoadingMore: StateFlow<Boolean> = _historyIsLoadingMore.asStateFlow()
    private val _historySearchResults = MutableStateFlow<List<ScanRecord>?>(null)
    val historySearchResults: StateFlow<List<ScanRecord>?> = _historySearchResults.asStateFlow()
    private var historyStatusFilter: HealthStatus? = null
    private var historyLastCursor: DocumentSnapshot? = null

    private val _farmsStripScans = MutableStateFlow<List<ScanRecord>?>(null)
    val farmsStripScans: StateFlow<List<ScanRecord>?> = _farmsStripScans.asStateFlow()
    private val _farmsStripHasMore = MutableStateFlow(false)
    val farmsStripHasMore: StateFlow<Boolean> = _farmsStripHasMore.asStateFlow()
    private val _farmsStripIsLoadingMore = MutableStateFlow(false)
    val farmsStripIsLoadingMore: StateFlow<Boolean> = _farmsStripIsLoadingMore.asStateFlow()
    private var farmsStripLastCursor: DocumentSnapshot? = null

    private val originalScanByKey = ConcurrentHashMap<String, Pair<ScanRecord, String>>()
    private val originalComparisonByKey = ConcurrentHashMap<String, Pair<String?, List<String>>>()
    private val translationCache = ConcurrentHashMap<String, TranslatedScanContent>()

    private val syncSignal = Channel<Long>(Channel.CONFLATED)
    private var knownPendingIds: Set<String> = pendingScans.value.mapTo(HashSet()) { it.id }
    private var lastOfflineBitmap: Bitmap? = null
    private var activeOriginalBitmap: Bitmap? = null
    private var activeActualAfterBitmap: Bitmap? = null
    private data class PendingSaveRetryPayload(
        val scan: ScanRecord,
        val encodedImage: String?,
        val bitmap: Bitmap,
        val parentScan: ScanRecord?,
        val source: ScanImageSource,
        val lastThrowable: Throwable? = null
    )
    @Volatile
    private var pendingRetrySavePayload: PendingSaveRetryPayload? = null
    private var analyzeJob: Job? = null
    private var followUpJob: Job? = null
    private var retrySyncJob: Job? = null
    private var beforeAfterLoadJob: Job? = null
    private var beforeAfterCompareJob: Job? = null
    private var translateActiveJob: Job? = null
    private var translateHistoryJob: Job? = null
    private var preloadNearbyJob: Job? = null
    private var nearbySearchJob: Job? = null
    private var weatherJob: Job? = null
    private var migrationJob: Job? = null
    private var historyPageJob: Job? = null
    private var farmsStripJob: Job? = null
    private var historySearchJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { reminderRepository?.rescheduleAllActiveAlarms() }
            runCatching {
                val entries = DiseaseKnowledgeCatalog.loadEntries(appContext)
                if (entries.isNotEmpty()) {
                    diseaseGuideDao?.upsertAll(entries.map { it.toEntity() })
                }
            }
            if (languageRepository?.getPendingAccountDeletionUid() == currentUserId) {
                _accountDeletionState.value = AccountDeletionUiState.Confirming
            }
        }
        languageRepository?.let { langRepo ->
            viewModelScope.launch {
                langRepo.cachedWeatherJsonFlow.collect { cachedJson ->
                    if (_weatherUiState.value.report == null && !cachedJson.isNullOrBlank()) {
                        val decoded = WeatherRepository.decodeReportJson(cachedJson, asCache = true)
                        if (decoded != null) {
                            _weatherUiState.value = _weatherUiState.value.copy(report = decoded)
                            syncFeedRiskBanner(decoded, _currentLanguage.value)
                        }
                    }
                }
            }
            viewModelScope.launch {
                langRepo.feedLikedIdsFlow.collect { liked ->
                    _agriFeedUiState.value = _agriFeedUiState.value.copy(likedIds = liked)
                }
            }
            viewModelScope.launch {
                langRepo.feedBookmarkedIdsFlow.collect { saved ->
                    _agriFeedUiState.value = _agriFeedUiState.value.copy(bookmarkedIds = saved)
                }
            }
            viewModelScope.launch {
                langRepo.feedSeenIdsFlow.collect { seen ->
                    _agriFeedUiState.value = _agriFeedUiState.value.copy(seenIds = seen)
                }
            }
        }
        // Preload cached or live Agri Feed headlines so the Home top-bar badge stays current.
        loadAgriFeed(_currentLanguage.value, forceRefresh = false)
        // Dedicated serialized sync worker: never drops offline -> online recovery events or enters error spin loops.
        viewModelScope.launch {
            for (settleDelayMs in syncSignal) {
                if (settleDelayMs > 0L) {
                    delay(settleDelayMs)
                }
                if (!activeSessionCancelled.value && networkMonitor.refresh()) {
                    syncPendingScansInternal(_currentLanguage.value, allowAutoRetrySchedule = true)
                }
            }
        }

        // Observe connectivity transitions (including initial online start and any offline -> online recovery).
        viewModelScope.launch {
            var wasOnline = isOnline.value
            if (wasOnline && !activeSessionCancelled.value) {
                syncUserConsentRecord(_currentLanguage.value)
                preloadNearbyIfNeeded(_currentLanguage.value)
                refreshWeather(_currentLanguage.value, forceRefresh = false)
                triggerLegacyMediaMigration()
                syncSignal.trySend(0L)
            }
            isOnline.collect { online ->
                AnalyticsEvents.updateDiagnosticKeys(
                    isOnline = online,
                    appCheckMode = currentAppCheckMode.label
                )
                if (online && !activeSessionCancelled.value) {
                    launch(Dispatchers.IO) {
                        runCatching { aiRepository.warmUpAppCheckIfReady() }
                    }
                    syncUserConsentRecord(_currentLanguage.value)
                    preloadNearbyIfNeeded(_currentLanguage.value)
                    refreshWeather(_currentLanguage.value, forceRefresh = false)
                    triggerLegacyMediaMigration()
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
        translateActiveJob?.cancel()
        translateHistoryJob?.cancel()
        preloadNearbyJob?.cancel()
        nearbySearchJob?.cancel()
        weatherJob?.cancel()
        syncSignal.close()
        networkMonitor.unregister()
        offlineAnalyzer.close()
    }

    fun refreshWeather(
        language: AppLanguage = _currentLanguage.value,
        forceRefresh: Boolean = true
    ) {
        val repo = weatherRepository ?: return
        if (!remoteConfigRepository.snapshot.value.weatherAlertsEnabled) return
        if (!forceRefresh) {
            val existing = _weatherUiState.value.report
            if (existing != null && !existing.fromCache &&
                (System.currentTimeMillis() - existing.fetchedAtEpochMs) < WeatherRepository.CACHE_STALE_MS
            ) {
                return
            }
            if (weatherJob?.isActive == true) return
        }
        if (!networkMonitor.refresh()) {
            _weatherUiState.value = _weatherUiState.value.copy(
                isLoading = false,
                errorMessage = if (_weatherUiState.value.report == null) {
                    stringsFor(language).weatherFetchFailedHint
                } else {
                    null
                }
            )
            return
        }
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _weatherUiState.value = _weatherUiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val farmHint = resolvedLocationHint()
                val resolved = runCatching {
                    nearbyLocator?.resolveCoordinatesForWeather(farmHint, language)
                }.getOrNull()
                val cachedLoc = cachedNearbyAgro.value
                val lat = resolved?.latitude ?: cachedLoc?.latitude ?: WeatherRepository.DEFAULT_LAT
                val lon = resolved?.longitude ?: cachedLoc?.longitude ?: WeatherRepository.DEFAULT_LON
                val defaultLabel = if (language == AppLanguage.BANGLA) "ঢাকা, বাংলাদেশ" else "Dhaka, Bangladesh"
                val label = resolved?.locationLabel?.takeIf { it.isNotBlank() }
                    ?: cachedLoc?.locationLabel?.takeIf { it.isNotBlank() }
                    ?: farmHint
                    ?: defaultLabel

                val result = repo.fetchLiveWeather(lat, lon, label)
                result.fold(
                    onSuccess = { report ->
                        _weatherUiState.value = WeatherUiState(
                            isLoading = false,
                            report = report,
                            errorMessage = null
                        )
                        syncFeedRiskBanner(report, language)
                        runCatching {
                            languageRepository?.saveCachedWeatherJson(
                                WeatherRepository.encodeReportJson(report)
                            )
                        }
                    },
                    onFailure = {
                        _weatherUiState.value = _weatherUiState.value.copy(
                            isLoading = false,
                            errorMessage = stringsFor(language).weatherFetchFailedHint
                        )
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                _weatherUiState.value = _weatherUiState.value.copy(
                    isLoading = false,
                    errorMessage = stringsFor(language).weatherFetchFailedHint
                )
            }
        }
    }

    private fun resolvedLocationHint(): String? =
        (farmsState.value as? UiState.Success)?.data?.firstOrNull()?.location?.takeIf { it.isNotBlank() }
            ?: userDistrictUpazila.value.takeIf { it.isNotBlank() }

    fun preloadNearbyIfNeeded(language: AppLanguage = _currentLanguage.value) {
        val locator = nearbyLocator ?: return
        if (!locator.hasLocationPermission() || !networkMonitor.refresh()) return
        if (cachedNearbyAgro.value != null || preloadNearbyJob?.isActive == true) return
        preloadNearbyJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val farmHint = resolvedLocationHint()
                locator.resolveNearbyContext(
                    snapshot = null,
                    farmLocationHint = farmHint,
                    language = language,
                    userId = currentUserId
                )
            }
        }
    }

    /**
     * Re-checks app location permission and system GPS state.
     * Returns true when location capability just improved (permission granted,
     * upgraded from approximate to precise, or system GPS turned back on).
     */
    fun refreshLocationPermissionFlag(): Boolean {
        val locator = nearbyLocator ?: return false
        val prev = _nearbyUiState.value
        val hasPerm = locator.hasLocationPermission()
        val hasFine = locator.hasFineLocationPermission()
        val approxOnly = locator.isApproximateLocationOnly()
        val sysLocOn = locator.isSystemLocationEnabled()

        val gainedPermission = !prev.hasLocationPermission && hasPerm
        val upgradedToFine = prev.isApproximatePermissionOnly && !approxOnly && hasFine
        val turnedOnSystemGps = !prev.isSystemLocationEnabled && sysLocOn
        val improved = gainedPermission || upgradedToFine || turnedOnSystemGps

        val nextIssue = when {
            !hasPerm -> LocationIssueReason.PERMISSION_DENIED
            !sysLocOn -> LocationIssueReason.SYSTEM_LOCATION_OFF
            approxOnly -> LocationIssueReason.APPROXIMATE_PERMISSION_ONLY
            improved -> LocationIssueReason.NONE
            else -> prev.locationIssue
        }
        val nextApprox = when {
            approxOnly || !sysLocOn -> true
            improved -> false
            else -> prev.isApproximateLocation
        }

        _nearbyUiState.value = prev.copy(
            hasLocationPermission = hasPerm,
            isSystemLocationEnabled = sysLocOn,
            isApproximatePermissionOnly = approxOnly,
            isApproximateLocation = nextApprox,
            locationIssue = nextIssue
        )
        return improved
    }

    fun loadNearbyPlaces(
        language: AppLanguage = _currentLanguage.value,
        forceRefresh: Boolean = true,
        debounceMs: Long = 0L
    ) {
        val locator = nearbyLocator ?: return
        refreshLocationPermissionFlag()
        val curNearby = _nearbyUiState.value
        if (!forceRefresh &&
            curNearby.places.isNotEmpty() &&
            !curNearby.fromOfflineCache &&
            !curNearby.usingFallbackOffices &&
            !curNearby.isApproximateLocation &&
            curNearby.isSystemLocationEnabled &&
            !curNearby.isApproximatePermissionOnly
        ) {
            return
        }
        nearbySearchJob?.cancel()
        val radiusMeters = (_nearbyUiState.value.radiusKm * 1000).coerceIn(1_000, 25_000)
        val selectedCategories = _nearbyUiState.value.selectedTypeFilter?.let { setOf(it) }
            ?: PlaceType.entries.toSet()
        val cachedFallback = cachedNearbyAgro.value
        _nearbyUiState.value = _nearbyUiState.value.copy(
            isLoading = true,
            errorMessage = null,
            userLatitude = _nearbyUiState.value.userLatitude ?: cachedFallback?.latitude,
            userLongitude = _nearbyUiState.value.userLongitude ?: cachedFallback?.longitude,
            locationLabel = _nearbyUiState.value.locationLabel ?: cachedFallback?.locationLabel,
            places = if (_nearbyUiState.value.places.isEmpty() && cachedFallback != null) {
                cachedFallback.richPlacesList()
            } else {
                _nearbyUiState.value.places
            }
        )
        nearbySearchJob = viewModelScope.launch {
            try {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                val farmHint = resolvedLocationHint()
                val result = locator.searchNearbyPlaces(
                    radiusMeters = radiusMeters,
                    farmLocationHint = farmHint,
                    language = language,
                    userId = currentUserId,
                    forceRefresh = forceRefresh,
                    categories = selectedCategories
                )
                val currentSelectedId = _nearbyUiState.value.selectedPlace?.id
                _nearbyUiState.value = _nearbyUiState.value.copy(
                    places = result.places,
                    selectedPlace = currentSelectedId?.let { selId ->
                        result.places.firstOrNull { it.id == selId }
                    },
                    userLatitude = result.latitude,
                    userLongitude = result.longitude,
                    locationLabel = result.locationLabel,
                    isLoading = false,
                    isApproximateLocation = result.isApproximateLocation,
                    fromOfflineCache = result.fromOfflineCache,
                    usingFallbackOffices = result.usingFallbackOffices,
                    hasLocationPermission = locator.hasLocationPermission(),
                    isSystemLocationEnabled = result.isSystemLocationEnabled,
                    isApproximatePermissionOnly = result.isApproximatePermissionOnly,
                    locationIssue = result.locationIssue,
                    errorMessage = null
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _nearbyUiState.value = _nearbyUiState.value.copy(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: stringsFor(language).errorGeneric
                )
            }
        }
    }

    fun refreshNearbyPlaces(language: AppLanguage = _currentLanguage.value) {
        loadNearbyPlaces(language = language, forceRefresh = true)
    }

    fun setNearbyTypeFilter(type: PlaceType?) {
        val current = _nearbyUiState.value
        val nextFilter = if (current.selectedTypeFilter == type) null else type
        val currentSelected = current.selectedPlace
        val keepSelected = if (currentSelected != null && (nextFilter == null || currentSelected.type == nextFilter)) {
            currentSelected
        } else {
            null
        }
        _nearbyUiState.value = current.copy(
            selectedTypeFilter = nextFilter,
            selectedPlace = keepSelected
        )
        if (_nearbyUiState.value.places.isEmpty() && nearbyLocator != null) {
            loadNearbyPlaces(language = _currentLanguage.value, forceRefresh = false, debounceMs = 350L)
        }
    }

    fun setNearbyRadiusKm(radiusKm: Int, language: AppLanguage = _currentLanguage.value) {
        val safeKm = radiusKm.coerceIn(1, 25)
        if (_nearbyUiState.value.radiusKm == safeKm && _nearbyUiState.value.places.isNotEmpty()) return
        _nearbyUiState.value = _nearbyUiState.value.copy(radiusKm = safeKm)
        loadNearbyPlaces(language = language, forceRefresh = false, debounceMs = 350L)
    }

    fun selectNearbyPlace(place: NearbyPlace?) {
        _nearbyUiState.value = _nearbyUiState.value.copy(selectedPlace = place)
    }

    fun selectHistoryScan(scan: ScanRecord?) {
        followUpJob?.cancel()
        _followUpState.value = FollowUpUiState.Idle
        translateHistoryJob?.cancel()
        if (scan == null) {
            _historySelectedScan.value = null
            updateTranslatingFlag()
            return
        }
        val key = scanCacheKey(scan)
        originalScanByKey.putIfAbsent(key, scan to "")
        val targetLang = _currentLanguage.value
        if (scan.languageCode == targetLang.code) {
            _historySelectedScan.value = scan
            updateTranslatingFlag()
            return
        }
        val cached = translationCache["$key:${targetLang.code}"]
        if (cached != null) {
            _historySelectedScan.value = applyTranslationToScan(scan, cached, targetLang)
            updateTranslatingFlag()
            return
        }
        val (origScan, _) = originalScanByKey[key] ?: (scan to "")
        if (origScan.languageCode == targetLang.code) {
            _historySelectedScan.value = origScan.mergeMutableMetadataFrom(scan)
            updateTranslatingFlag()
            return
        }
        val localTranslated = applyLocalCatalogFallbackTranslation(origScan, "", targetLang)
        _historySelectedScan.value = localTranslated.first.mergeMutableMetadataFrom(scan)
        if (!networkMonitor.refresh()) {
            updateTranslatingFlag()
            return
        }
        translateHistoryJob = viewModelScope.launch {
            _isTranslatingResult.value = true
            try {
                val res = aiRepository.translateScanContent(
                    scan = origScan,
                    agronomistNote = "",
                    comparisonSummary = null,
                    observedDifferences = emptyList(),
                    followUpQuestion = null,
                    followUpAnswer = null,
                    targetLanguage = targetLang
                )
                res.onSuccess { translated ->
                    translationCache["$key:${targetLang.code}"] = translated
                    val currentHist = _historySelectedScan.value
                    if (currentHist != null && scanCacheKey(currentHist) == key && _currentLanguage.value == targetLang) {
                        _historySelectedScan.value = applyTranslationToScan(origScan, translated, targetLang)
                            .mergeMutableMetadataFrom(currentHist)
                    }
                }
            } finally {
                updateTranslatingFlag()
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        val changed = _currentLanguage.value != language
        _currentLanguage.value = language
        AnalyticsEvents.updateDiagnosticKeys(languageCode = language.code)
        if (!changed) return

        // 1) Immediately translate active ScanScreen diagnosis result if present
        val activeDiag = _diagnosisState.value
        if (activeDiag is DiagnosisUiState.Success) {
            val currentScan = activeDiag.scan
            val key = scanCacheKey(currentScan)
            originalScanByKey.putIfAbsent(key, currentScan to activeDiag.agronomistNote)
            val (origScan, origNote) = originalScanByKey[key] ?: (currentScan to activeDiag.agronomistNote)

            val ba = _beforeAfterState.value
            val origCompPair = if (ba.activeScanId.isNotBlank()) originalComparisonByKey[ba.activeScanId] else null
            val activeFollowUp = _followUpState.value
            val fQuestion = when (activeFollowUp) {
                is FollowUpUiState.Done -> activeFollowUp.question
                is FollowUpUiState.Streaming -> activeFollowUp.question
                else -> null
            }
            val fAnswer = when (activeFollowUp) {
                is FollowUpUiState.Done -> activeFollowUp.answer
                is FollowUpUiState.Streaming -> activeFollowUp.answer
                else -> null
            }

            translateActiveJob?.cancel()

            val refreshedSaveErr = if (!activeDiag.savedToHistory && activeDiag.saveErrorMessage != null) {
                mapFirestoreSaveError(pendingRetrySavePayload?.lastThrowable, language)
            } else {
                activeDiag.saveErrorMessage
            }

            if (origScan.languageCode == language.code) {
                _diagnosisState.value = activeDiag.copy(
                    scan = origScan.mergeMutableMetadataFrom(currentScan),
                    agronomistNote = origNote,
                    saveErrorMessage = refreshedSaveErr
                )
                if (origCompPair != null && ba.activeScanId == key) {
                    _beforeAfterState.value = ba.copy(
                        comparisonSummary = origCompPair.first,
                        observedDifferences = origCompPair.second
                    )
                }
            } else {
                val cached = translationCache["$key:${language.code}"]
                if (cached != null) {
                    _diagnosisState.value = activeDiag.copy(
                        scan = applyTranslationToScan(origScan, cached, language)
                            .mergeMutableMetadataFrom(currentScan),
                        agronomistNote = cached.agronomistNote,
                        saveErrorMessage = refreshedSaveErr
                    )
                    if (!cached.comparisonSummary.isNullOrBlank() || cached.observedDifferences.isNotEmpty()) {
                        _beforeAfterState.value = _beforeAfterState.value.copy(
                            comparisonSummary = cached.comparisonSummary ?: _beforeAfterState.value.comparisonSummary,
                            observedDifferences = cached.observedDifferences.ifEmpty { _beforeAfterState.value.observedDifferences }
                        )
                    }
                    if (!cached.followUpAnswer.isNullOrBlank() && fQuestion != null) {
                        _followUpState.value = FollowUpUiState.Done(
                            question = cached.followUpQuestion ?: fQuestion,
                            answer = cached.followUpAnswer
                        )
                    }
                } else {
                    val (fallbackScan, fallbackNote) = applyLocalCatalogFallbackTranslation(origScan, origNote, language)
                    _diagnosisState.value = activeDiag.copy(
                        scan = fallbackScan.mergeMutableMetadataFrom(currentScan),
                        agronomistNote = fallbackNote,
                        saveErrorMessage = refreshedSaveErr
                    )
                    if (networkMonitor.refresh()) {
                        translateActiveJob = viewModelScope.launch {
                            _isTranslatingResult.value = true
                            try {
                                val res = aiRepository.translateScanContent(
                                    scan = origScan,
                                    agronomistNote = origNote,
                                    comparisonSummary = origCompPair?.first ?: ba.comparisonSummary,
                                    observedDifferences = origCompPair?.second ?: ba.observedDifferences,
                                    followUpQuestion = fQuestion,
                                    followUpAnswer = fAnswer,
                                    targetLanguage = language
                                )
                                res.onSuccess { translated ->
                                    translationCache["$key:${language.code}"] = translated
                                    val latestDiag = _diagnosisState.value
                                    if (latestDiag is DiagnosisUiState.Success &&
                                        scanCacheKey(latestDiag.scan) == key &&
                                        _currentLanguage.value == language
                                    ) {
                                        _diagnosisState.value = latestDiag.copy(
                                            scan = applyTranslationToScan(origScan, translated, language)
                                                .mergeMutableMetadataFrom(latestDiag.scan),
                                            agronomistNote = translated.agronomistNote
                                        )
                                        val latestBa = _beforeAfterState.value
                                        if (latestBa.activeScanId == key &&
                                            (!translated.comparisonSummary.isNullOrBlank() || translated.observedDifferences.isNotEmpty())
                                        ) {
                                            _beforeAfterState.value = latestBa.copy(
                                                comparisonSummary = translated.comparisonSummary ?: latestBa.comparisonSummary,
                                                observedDifferences = translated.observedDifferences.ifEmpty { latestBa.observedDifferences }
                                            )
                                        }
                                        val latestFollowUp = _followUpState.value
                                        if (latestFollowUp is FollowUpUiState.Done && !translated.followUpAnswer.isNullOrBlank()) {
                                            _followUpState.value = FollowUpUiState.Done(
                                                question = translated.followUpQuestion ?: latestFollowUp.question,
                                                answer = translated.followUpAnswer
                                            )
                                        }
                                    }
                                }
                            } finally {
                                updateTranslatingFlag()
                            }
                        }
                    }
                }
            }
        }

        // 2) Immediately translate active History detail sheet scan if open
        val activeHistory = _historySelectedScan.value
        if (activeHistory != null) {
            val hKey = scanCacheKey(activeHistory)
            originalScanByKey.putIfAbsent(hKey, activeHistory to "")
            val (origHist, _) = originalScanByKey[hKey] ?: (activeHistory to "")
            translateHistoryJob?.cancel()

            if (origHist.languageCode == language.code) {
                _historySelectedScan.value = origHist.mergeMutableMetadataFrom(activeHistory)
            } else {
                val cached = translationCache["$hKey:${language.code}"]
                if (cached != null) {
                    _historySelectedScan.value = applyTranslationToScan(origHist, cached, language)
                        .mergeMutableMetadataFrom(activeHistory)
                } else {
                    val (fallbackHist, _) = applyLocalCatalogFallbackTranslation(origHist, "", language)
                    _historySelectedScan.value = fallbackHist.mergeMutableMetadataFrom(activeHistory)
                    if (networkMonitor.refresh()) {
                        val hBa = _beforeAfterState.value
                        val hCompOrig = if (hBa.activeScanId == hKey) originalComparisonByKey[hKey] else null
                        val hFollow = _followUpState.value as? FollowUpUiState.Done
                        translateHistoryJob = viewModelScope.launch {
                            _isTranslatingResult.value = true
                            try {
                                val res = aiRepository.translateScanContent(
                                    scan = origHist,
                                    agronomistNote = "",
                                    comparisonSummary = hCompOrig?.first ?: hBa.comparisonSummary.takeIf { hBa.activeScanId == hKey },
                                    observedDifferences = hCompOrig?.second ?: if (hBa.activeScanId == hKey) hBa.observedDifferences else emptyList(),
                                    followUpQuestion = hFollow?.question,
                                    followUpAnswer = hFollow?.answer,
                                    targetLanguage = language
                                )
                                res.onSuccess { translated ->
                                    translationCache["$hKey:${language.code}"] = translated
                                    val curr = _historySelectedScan.value
                                    if (curr != null && scanCacheKey(curr) == hKey && _currentLanguage.value == language) {
                                        _historySelectedScan.value = applyTranslationToScan(origHist, translated, language)
                                            .mergeMutableMetadataFrom(curr)
                                        val latestBa = _beforeAfterState.value
                                        if (latestBa.activeScanId == hKey &&
                                            (!translated.comparisonSummary.isNullOrBlank() || translated.observedDifferences.isNotEmpty())
                                        ) {
                                            _beforeAfterState.value = latestBa.copy(
                                                comparisonSummary = translated.comparisonSummary ?: latestBa.comparisonSummary,
                                                observedDifferences = translated.observedDifferences.ifEmpty { latestBa.observedDifferences }
                                            )
                                        }
                                        val latestFollowUp = _followUpState.value
                                        if (latestFollowUp is FollowUpUiState.Done && !translated.followUpAnswer.isNullOrBlank()) {
                                            _followUpState.value = FollowUpUiState.Done(
                                                question = translated.followUpQuestion ?: latestFollowUp.question,
                                                answer = translated.followUpAnswer
                                            )
                                        }
                                    }
                                }
                            } finally {
                                updateTranslatingFlag()
                            }
                        }
                    }
                }
            }
        }
        updateTranslatingFlag()
    }

    private fun updateTranslatingFlag() {
        _isTranslatingResult.value =
            translateActiveJob?.isActive == true || translateHistoryJob?.isActive == true
    }

    private fun scanCacheKey(scan: ScanRecord): String =
        scan.id.takeIf { it.isNotBlank() }
            ?: "unsaved_${scan.cropType}_${scan.diseaseName}_${scan.confidencePercent}"

    private fun applyTranslationToScan(
        base: ScanRecord,
        t: TranslatedScanContent,
        targetLang: AppLanguage
    ): ScanRecord = base.copy(
        cropDisplayName = t.cropDisplayName.ifBlank { base.cropEnum().label(stringsFor(targetLang)) },
        cropVariety = t.cropVariety ?: base.cropVariety,
        plantOverview = t.plantOverview ?: base.plantOverview,
        diseaseName = t.diseaseName.ifBlank { base.diseaseName },
        summary = t.summary.ifBlank { base.summary },
        symptoms = t.symptoms.ifEmpty { base.symptoms },
        immediateActions = t.immediateActions.ifEmpty { base.immediateActions },
        preventionTips = t.preventionTips.ifEmpty { base.preventionTips },
        nearbySummary = t.nearbySummary ?: base.nearbySummary,
        candidateDiseases = if (t.candidateDiseases.isNotEmpty()) {
            t.candidateDiseases.map { it.toWireString() }
        } else {
            base.candidateDiseases
        },
        recommendedProducts = if (t.recommendedProducts.isNotEmpty()) {
            t.recommendedProducts.map { it.toWireString() }
        } else {
            base.recommendedProducts
        },
        languageCode = targetLang.code
    )

    private fun applyLocalCatalogFallbackTranslation(
        origScan: ScanRecord,
        origNote: String,
        targetLang: AppLanguage
    ): Pair<ScanRecord, String> {
        val strings = stringsFor(targetLang)
        val isBn = targetLang == AppLanguage.BANGLA
        val cropEnum = origScan.cropEnum()
        val cropLabel = if (cropEnum != CropType.AUTO && cropEnum != CropType.OTHER) {
            cropEnum.label(strings)
        } else {
            origScan.cropDisplayName
        }
        val matchedGuide = diseaseGuides.value.firstOrNull { g ->
            val sciMatch = origScan.scientificName.isNotBlank() &&
                g.scientificName.equals(origScan.scientificName.trim(), ignoreCase = true)
            val titleMatch = g.titleBn.equals(origScan.diseaseName.trim(), ignoreCase = true) ||
                g.titleEn.equals(origScan.diseaseName.trim(), ignoreCase = true)
            sciMatch || titleMatch
        }
        val translatedScan = if (matchedGuide != null) {
            val actions = if (isBn) matchedGuide.immediateActionsBn else matchedGuide.immediateActionsEn
            val controlText = if (isBn) matchedGuide.controlBn else matchedGuide.controlEn
            val preventionText = matchedGuide.resolvedPrevention(targetLang)
            origScan.copy(
                cropDisplayName = cropLabel,
                diseaseName = if (isBn) matchedGuide.titleBn else matchedGuide.titleEn,
                summary = matchedGuide.resolvedPossibleCause(targetLang).ifBlank { origScan.summary },
                symptoms = listOf(if (isBn) matchedGuide.symptomsBn else matchedGuide.symptomsEn)
                    .filter { it.isNotBlank() },
                immediateActions = actions.ifEmpty {
                    controlText.split("।", ".", ";")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                },
                preventionTips = listOf(preventionText).filter { it.isNotBlank() },
                languageCode = targetLang.code
            )
        } else {
            origScan.copy(
                cropDisplayName = cropLabel,
                languageCode = targetLang.code
            )
        }
        val translatedNote = origNote.ifBlank { strings.resultAgronomistDefault }
        return translatedScan to translatedNote
    }

    private fun ScanRecord.mergeMutableMetadataFrom(other: ScanRecord): ScanRecord = copy(
        id = other.id.ifBlank { id },
        treatmentStartedAt = other.treatmentStartedAt ?: treatmentStartedAt,
        lastFollowUpScanId = other.lastFollowUpScanId ?: lastFollowUpScanId,
        recoveryProbability = other.recoveryProbability ?: recoveryProbability,
        feedbackHelpful = other.feedbackHelpful ?: feedbackHelpful,
        feedbackReason = other.feedbackReason ?: feedbackReason,
        feedbackAt = other.feedbackAt ?: feedbackAt
    )

    fun refreshNetworkAndSync(language: AppLanguage = _currentLanguage.value) {
        _currentLanguage.value = language
        if (networkMonitor.refresh()) {
            syncUserConsentRecord(language)
            refreshWeather(language, forceRefresh = false)
            syncSignal.trySend(0L)
        }
    }

    fun syncUserConsentRecord(
        language: AppLanguage = _currentLanguage.value,
        requiredVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION
    ) {
        val langRepo = languageRepository ?: return
        if (currentUserId.isBlank() || activeSessionCancelled.value) return
        viewModelScope.launch {
            if (!networkMonitor.refresh()) return@launch
            val state = langRepo.consentStateFlow.firstOrNull() ?: return@launch
            if (!state.isAcceptedForVersion(requiredVersion)) return@launch
            val syncedVersion = langRepo.getSyncedConsentVersion(currentUserId)
            if (syncedVersion >= state.termsVersion) return@launch
            val res = repository.syncUserConsentIfNeeded(
                userId = currentUserId,
                termsVersion = state.termsVersion,
                appVersion = BuildConfig.VERSION_NAME,
                languageCode = language.code,
                analyticsEnabled = state.analyticsEnabled
            )
            if (res.isSuccess) {
                runCatching { langRepo.markConsentSynced(currentUserId, state.termsVersion) }
            }
        }
    }

    fun setAnalyticsConsentEnabled(enabled: Boolean) {
        val langRepo = languageRepository ?: return
        viewModelScope.launch {
            langRepo.setConsentAnalytics(enabled)
            val updatedState = (consentState.value ?: langRepo.consentStateFlow.firstOrNull())
                ?.copy(analyticsEnabled = enabled)
            appContext?.let { ctx ->
                ConsentTelemetryController.sync(ctx, updatedState)
            }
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
        translateActiveJob?.cancel()
        lastOfflineBitmap = null
        pendingRetrySavePayload = null
        _duplicateScanPrompt.value = null
        _diagnosisState.value = DiagnosisUiState.Idle
        _followUpState.value = FollowUpUiState.Idle
        updateTranslatingFlag()
    }

    fun dismissDuplicateScanPrompt() {
        _duplicateScanPrompt.value = null
    }

    fun viewDuplicateScanResult(prompt: DuplicateScanPrompt, language: AppLanguage) {
        _duplicateScanPrompt.value = null
        val strings = stringsFor(language)
        if (prompt.matchedScan.id.isNotBlank()) {
            ScanImageCodec.putCachedBitmapForScan(prompt.matchedScan.id, prompt.bitmap)
        }
        originalScanByKey[scanCacheKey(prompt.matchedScan)] =
            prompt.matchedScan to strings.resultAgronomistDefault
        _diagnosisState.value = DiagnosisUiState.Success(
            scan = prompt.matchedScan,
            savedToHistory = true,
            agronomistNote = strings.resultAgronomistDefault
        )
        val activeLang = _currentLanguage.value
        if (activeLang != language || prompt.matchedScan.languageCode != activeLang.code) {
            setLanguage(activeLang)
        }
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

    fun onReauthSucceeded(language: AppLanguage = _currentLanguage.value) {
        val currentDiag = _diagnosisState.value
        if (currentDiag is DiagnosisUiState.Error && currentDiag.requiresReauth) {
            _diagnosisState.value = DiagnosisUiState.Idle
        }
        val currentFollowUp = _followUpState.value
        if (currentFollowUp is FollowUpUiState.Error && currentFollowUp.requiresReauth) {
            _followUpState.value = FollowUpUiState.Idle
        }
        val currentBa = _beforeAfterState.value
        if (currentBa.requiresReauth) {
            _beforeAfterState.value = currentBa.copy(
                errorMessage = null,
                requiresReauth = false
            )
        }
        _syncStatusMessage.value = stringsFor(language).authReauthSuccessMsg
        if (networkMonitor.refresh()) {
            syncSignal.trySend(0L)
        }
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

    fun startFollowUpScanById(scanId: String) {
        if (scanId.isBlank()) return
        val inScans = (scansState.value as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.id == scanId }
        val inPage = _historyPageScans.value.orEmpty().firstOrNull { it.id == scanId }
        val found = inScans ?: inPage
        if (found != null) {
            startFollowUpScan(found)
            return
        }
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                appContext?.let { ctx ->
                    HealthyCroppingDatabase.getInstance(ctx).scanCacheDao()
                        .getSnapshot(currentUserId)
                        .firstOrNull { it.id == scanId }
                        ?.toDomain()
                }
            }
            if (cached != null) {
                startFollowUpScan(cached)
            }
        }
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
            if (current.originalImage == null) {
                viewModelScope.launch {
                    val bmp = loadFullScanPhotoBitmap(scan)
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
                linkedFollowUp != null
            ) {
                viewModelScope.launch {
                    val afterBmp = loadFullScanPhotoBitmap(linkedFollowUp)
                    if (afterBmp != null &&
                        _beforeAfterState.value.activeScanId == scanKey &&
                        !_beforeAfterState.value.hasRemovedAfter &&
                        _beforeAfterState.value.actualAfterImage == null
                    ) {
                        activeActualAfterBitmap = afterBmp
                        _beforeAfterState.value = _beforeAfterState.value.copy(
                            actualAfterImage = afterBmp.asImageBitmap(),
                            recoveryProbability = (linkedFollowUp.recoveryProbability ?: scan.recoveryProbability)?.toInt(),
                            comparisonSummary = linkedFollowUp.summary.takeIf { it.isNotBlank() }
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
            val origBmp = loadFullScanPhotoBitmap(scan)
            val afterBmp = linkedFollowUp?.let { loadFullScanPhotoBitmap(it) }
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
            when (val decodeResult = ScanImageCodec.decodeScanBitmapFromUri(context, uri, maxDimPx = 1200)) {
                is ScanPhotoDecodeResult.Failure -> {
                    if (_beforeAfterState.value.activeScanId == scanKey || _beforeAfterState.value.activeScanId.isBlank()) {
                        _beforeAfterState.value = _beforeAfterState.value.copy(
                            activeScanId = scanKey,
                            isComparingActual = false,
                            errorMessage = if (decodeResult.isOutOfMemory) {
                                strings.scanPhotoMemoryError
                            } else {
                                strings.beforeAfterLoadError
                            }
                        )
                    }
                }
                is ScanPhotoDecodeResult.Success -> {
                    applyActualAfterBitmap(decodeResult.bitmap, scan, language)
                }
            }
        }
    }

    fun applyActualAfterBitmap(
        bitmap: Bitmap,
        scan: ScanRecord,
        language: AppLanguage
    ) {
        val scanKey = beforeAfterScanKey(scan)
        val strings = stringsFor(language)
        if (scan.isNonPlant()) {
            _beforeAfterState.value = _beforeAfterState.value.copy(
                recoveryProbability = null,
                isComparingActual = false
            )
            return
        }
        beforeAfterCompareJob?.cancel()

        beforeAfterCompareJob = viewModelScope.launch {
            val afterImageBitmap = withContext(Dispatchers.Default) {
                bitmap.asImageBitmap()
            }
            activeActualAfterBitmap = bitmap
            val existingOrig = activeOriginalBitmap ?: loadFullScanPhotoBitmap(scan)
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
                    originalComparisonByKey[scanKey] = cmp.comparisonSummary to cmp.observedDifferences
                    _beforeAfterState.value = _beforeAfterState.value.copy(
                        recoveryProbability = cmp.recoveryProbability,
                        comparisonSummary = cmp.comparisonSummary,
                        observedDifferences = cmp.observedDifferences,
                        isComparingActual = false,
                        errorMessage = null,
                        requiresReauth = false
                    )
                    if (scan.id.isNotBlank()) {
                        launch(Dispatchers.IO) {
                            val encodedAfter = ScanImageCodec.encodeToBase64(bitmap)
                            val encodedAfterThumb = ScanImageCodec.encodeThumbnailBase64(bitmap)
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
                                imageBase64 = null,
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
                                languageCode = language.code,
                                thumbBase64 = encodedAfterThumb
                            )
                            val saved = repository.saveScan(
                                userId = currentUserId,
                                scan = followUpRecord,
                                fullImageBase64 = encodedAfter
                            ).getOrNull()
                            if (saved != null && saved.id.isNotBlank()) {
                                ScanImageCodec.putCachedBitmapForScan(saved.id, bitmap)
                                prependScanToPagedLists(saved)
                                repository.linkFollowUpScan(currentUserId, scan.id, saved.id)
                                AnalyticsEvents.logFollowUpAdded()
                                val prevPct = scan.recoveryProbability?.toInt()
                                val delta = if (prevPct != null) cmp.recoveryProbability - prevPct else null
                                val trend = RecoveryTimelineAnalyzer.classifyTrend(scan, saved, delta)
                                runCatching {
                                    treatmentPlanRepository?.recordFollowUpOutcome(
                                        userId = currentUserId,
                                        parentScanId = scan.id,
                                        trend = trend,
                                        newRecoveryPercent = cmp.recoveryProbability
                                    )
                                }
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _beforeAfterState.value = _beforeAfterState.value.copy(
                        isComparingActual = false,
                        errorMessage = err.localizedMessage ?: strings.errorGeneric,
                        requiresReauth = CropAiRepository.isAuthExpiredError(err)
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
            errorMessage = null,
            requiresReauth = false
        )
    }

    fun markTreatmentStarted(scan: ScanRecord, language: AppLanguage) {
        val strings = stringsFor(language)
        if (scan.id.isBlank()) return
        viewModelScope.launch {
            repository.markTreatmentStarted(currentUserId, scan.id).fold(
                onSuccess = {
                    AnalyticsEvents.logTreatmentStarted()
                    val nowTs = Timestamp.now()
                    val currentDiag = _diagnosisState.value
                    if (currentDiag is DiagnosisUiState.Success && currentDiag.scan.id == scan.id) {
                        _diagnosisState.value = currentDiag.copy(
                            scan = currentDiag.scan.copy(treatmentStartedAt = nowTs)
                        )
                    }
                    val currentHist = _historySelectedScan.value
                    if (currentHist != null && currentHist.id == scan.id) {
                        _historySelectedScan.value = currentHist.copy(treatmentStartedAt = nowTs)
                    }
                    _syncStatusMessage.value = strings.treatmentStartedSuccessMsg
                },
                onFailure = { e ->
                    _actionError.value = e.localizedMessage ?: strings.errorGeneric
                }
            )
        }
    }

    fun submitScanFeedback(
        scan: ScanRecord,
        helpful: Boolean,
        reason: FeedbackReason? = null,
        language: AppLanguage = _currentLanguage.value
    ) {
        val strings = stringsFor(language)
        AnalyticsEvents.logFeedbackGiven()
        val resolvedReason = if (!helpful) reason?.wireName else null
        val nowTs = Timestamp.now()
        val currentDiag = _diagnosisState.value
        if (currentDiag is DiagnosisUiState.Success &&
            (currentDiag.scan.id == scan.id || (scan.id.isBlank() && scanCacheKey(currentDiag.scan) == scanCacheKey(scan)))
        ) {
            _diagnosisState.value = currentDiag.copy(
                scan = currentDiag.scan.copy(
                    feedbackHelpful = helpful,
                    feedbackReason = resolvedReason,
                    feedbackAt = nowTs
                )
            )
        }
        val currentHist = _historySelectedScan.value
        if (currentHist != null &&
            (currentHist.id == scan.id || (scan.id.isBlank() && scanCacheKey(currentHist) == scanCacheKey(scan)))
        ) {
            _historySelectedScan.value = currentHist.copy(
                feedbackHelpful = helpful,
                feedbackReason = resolvedReason,
                feedbackAt = nowTs
            )
        }
        if (scan.id.isBlank()) return
        viewModelScope.launch {
            repository.submitScanFeedback(
                userId = currentUserId,
                scanId = scan.id,
                helpful = helpful,
                reason = reason
            ).onFailure { e ->
                _actionError.value = e.localizedMessage ?: strings.errorGeneric
            }
        }
    }

    fun submitStructuredFeedback(
        scan: ScanRecord,
        verdict: String,
        correctCropId: String?,
        correctDiseaseId: String?,
        photoConsent: Boolean,
        reason: FeedbackReason?,
        language: AppLanguage = _currentLanguage.value
    ) {
        val strings = stringsFor(language)
        val helpful = verdict.equals("YES", ignoreCase = true)
        val resolvedReason = if (!helpful) reason?.wireName else null
        val nowTs = Timestamp.now()
        val currentDiag = _diagnosisState.value
        if (currentDiag is DiagnosisUiState.Success &&
            (currentDiag.scan.id == scan.id || (scan.id.isBlank() && scanCacheKey(currentDiag.scan) == scanCacheKey(scan)))
        ) {
            _diagnosisState.value = currentDiag.copy(
                scan = currentDiag.scan.copy(
                    feedbackHelpful = helpful,
                    feedbackReason = resolvedReason,
                    feedbackAt = nowTs
                )
            )
        }
        val currentHist = _historySelectedScan.value
        if (currentHist != null &&
            (currentHist.id == scan.id || (scan.id.isBlank() && scanCacheKey(currentHist) == scanCacheKey(scan)))
        ) {
            _historySelectedScan.value = currentHist.copy(
                feedbackHelpful = helpful,
                feedbackReason = resolvedReason,
                feedbackAt = nowTs
            )
        }
        AnalyticsEvents.logFeedbackGiven()
        viewModelScope.launch {
            val submission = FeedbackSubmission(
                userId = currentUserId,
                scanId = scan.id,
                verdict = if (helpful) "YES" else "NO",
                correctCropId = correctCropId,
                correctDiseaseId = correctDiseaseId,
                photoConsent = photoConsent,
                reason = resolvedReason
            )
            repository.submitStructuredFeedback(
                userId = currentUserId,
                feedback = submission,
                reason = reason
            ).onFailure { e ->
                _actionError.value = e.localizedMessage ?: strings.errorGeneric
            }
        }
    }

    fun startTreatmentPlan(scan: ScanRecord, language: AppLanguage) {
        val strings = stringsFor(language)
        val planRepo = treatmentPlanRepository
        if (planRepo == null) {
            markTreatmentStarted(scan, language)
            return
        }
        viewModelScope.launch {
            val farms = (farmsState.value as? UiState.Success)?.data.orEmpty()
            val linkedFarm = scan.farmId?.takeIf { it.isNotBlank() }?.let { fId ->
                farms.firstOrNull { it.id == fId }
            } ?: farms.firstOrNull { it.cropEnum() == scan.cropEnum() }
            planRepo.startTreatmentPlan(
                userId = currentUserId,
                scan = scan,
                language = language,
                expectedHarvestDateEpochMs = linkedFarm?.expectedHarvestDateEpochMs
            ).fold(
                onSuccess = {
                    if (scan.id.isNotBlank()) {
                        repository.markTreatmentStarted(currentUserId, scan.id)
                    }
                    val nowTs = Timestamp.now()
                    val currentDiag = _diagnosisState.value
                    if (currentDiag is DiagnosisUiState.Success && currentDiag.scan.id == scan.id) {
                        _diagnosisState.value = currentDiag.copy(
                            scan = currentDiag.scan.copy(treatmentStartedAt = nowTs)
                        )
                    }
                    val currentHist = _historySelectedScan.value
                    if (currentHist != null && currentHist.id == scan.id) {
                        _historySelectedScan.value = currentHist.copy(treatmentStartedAt = nowTs)
                    }
                    AnalyticsEvents.logTreatmentStarted()
                    _syncStatusMessage.value = strings.treatmentStartedSuccessMsg
                },
                onFailure = { e ->
                    _actionError.value = e.localizedMessage ?: strings.errorGeneric
                }
            )
        }
    }

    fun togglePlanStep(planId: String, stepId: String) {
        val planRepo = treatmentPlanRepository ?: return
        viewModelScope.launch {
            planRepo.toggleStepDone(currentUserId, planId, stepId)
        }
    }

    fun updatePlanCheckpoints(
        planId: String,
        days: List<Int>,
        scan: ScanRecord,
        language: AppLanguage
    ) {
        val planRepo = treatmentPlanRepository ?: return
        viewModelScope.launch {
            planRepo.updateFollowUpCheckpoints(
                userId = currentUserId,
                planId = planId,
                newDays = days,
                scan = scan,
                language = language
            )
        }
    }

    fun updateLocalUnitSettings(settings: LocalUnitSettings) {
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.setLocalUnitSettings(settings)
            } else {
                fallbackLocalUnitSettings.value = settings.sanitized()
            }
        }
    }

    fun toggleFarmWeatherMute(farm: FarmRecord, muted: Boolean, language: AppLanguage) {
        val strings = stringsFor(language)
        viewModelScope.launch {
            repository.updateFarm(
                userId = currentUserId,
                farm = farm.copy(weatherAlertsMuted = muted)
            ).onFailure { e ->
                _actionError.value = e.localizedMessage ?: strings.errorGeneric
            }
        }
    }

    fun refreshFarmWeatherAlerts(language: AppLanguage) {
        val ctx = appContext ?: return
        val repo = weatherRepository ?: return
        if (!networkMonitor.refresh()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                WeatherAlertWorker.refreshAndAlertFarms(
                    context = ctx,
                    userId = currentUserId,
                    language = language,
                    notifyUser = false,
                    weatherProvider = com.example.data.weather.MetNorwayWeatherProvider(repo)
                )
            }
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
                    AnalyticsEvents.logReminderCreated()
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

    fun updateCareReminder(
        reminderId: String,
        triggerAtEpochMs: Long,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        note: String?,
        language: AppLanguage
    ) {
        val repo = reminderRepository ?: return
        val strings = stringsFor(language)
        viewModelScope.launch {
            repo.updateReminder(
                userId = currentUserId,
                reminderId = reminderId,
                triggerAtEpochMs = triggerAtEpochMs,
                repeatRule = repeatRule,
                customIntervalDays = customIntervalDays,
                note = note
            ).fold(
                onSuccess = {
                    _syncStatusMessage.value = strings.reminderUpdatedMsg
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
        language: AppLanguage,
        bypassDuplicateCheck: Boolean = false,
        imageSource: ScanImageSource = ScanImageSource.UNKNOWN
    ) {
        _currentLanguage.value = language
        analyzeJob?.cancel()
        followUpJob?.cancel()
        pendingRetrySavePayload = null
        _duplicateScanPrompt.value = null
        _followUpState.value = FollowUpUiState.Idle
        val strings = stringsFor(language)
        val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
        val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }
        val activeParentScan = _followUpParentScan.value
        val effectiveImageSource = if (activeParentScan != null) {
            ScanImageSource.FOLLOW_UP
        } else {
            imageSource
        }

        analyzeJob = viewModelScope.launch {
            val photoHash = withContext(Dispatchers.Default) {
                runCatching { PerceptualPhotoHash.computeDHashHex(bitmap) }.getOrNull()
            }
            if (!bypassDuplicateCheck && activeParentScan == null && photoHash != null) {
                val duplicateMatch = findRecentDuplicateScan(photoHash, cropType)
                if (duplicateMatch != null) {
                    _duplicateScanPrompt.value = DuplicateScanPrompt(
                        matchedScan = duplicateMatch.first,
                        bitmap = bitmap,
                        cropType = cropType,
                        cropVariety = cleanVariety,
                        farmerNotes = cleanNotes,
                        selectedFarm = selectedFarm,
                        distanceBits = duplicateMatch.second,
                        imageSource = imageSource
                    )
                    return@launch
                }
            }

            _diagnosisState.value = DiagnosisUiState.Analyzing
            AnalyticsEvents.logScanStarted()
            if (languageRepository != null) {
                runCatching { languageRepository.incrementDailyScanCount() }
            } else {
                fallbackDailyScanCount.value = fallbackDailyScanCount.value + 1
            }
            if (forceOfflineCropDiagnosisDemo) {
                runOfflineDemoCropDiagnosis(
                    bitmap = bitmap,
                    cropType = cropType,
                    cropVariety = cleanVariety,
                    farmerNotes = cleanNotes,
                    selectedFarm = selectedFarm,
                    language = language,
                    photoHash = photoHash,
                    parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() }
                )
                return@launch
            }
            var capturedLocationSnapshot: LocationSnapshot? = null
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
                capturedLocationSnapshot = locationSnapshot

                if (!networkMonitor.refresh()) {
                    handleOfflinePreliminaryCheck(
                        bitmap = bitmap,
                        cropType = cropType,
                        cropVariety = cleanVariety,
                        farmerNotes = cleanNotes,
                        selectedFarm = selectedFarm,
                        locationSnapshot = locationSnapshot,
                        language = language,
                        parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() },
                        isAutoFallbackFromOnline = true
                    )
                    AnalyticsEvents.logScanCompleted(
                        trustLevel = "preliminary_offline",
                        online = false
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
                            parentScan = activeParentScan,
                            farmContext = selectedFarm,
                            imageSource = effectiveImageSource,
                            isOnlineHint = true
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
                        val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(
                            nearbyContext?.latitude,
                            nearbyContext?.longitude
                        )
                        val encodedThumb = withContext(Dispatchers.Default) {
                            runCatching { ScanImageCodec.encodeThumbnailBase64(bitmap) }.getOrNull()
                        }
                        val qualityResult = diagnosis.qualityResult ?: withContext(Dispatchers.Default) {
                            ImageQualityAnalyzer.analyzeBitmap(
                                bitmap,
                                remoteConfigRepository.current().toImageQualityConfig()
                            )
                        }
                        val draftScan = ScanRecord(
                            userId = currentUserId,
                            cropType = resolvedCrop.wireName,
                            cropDisplayName = resolvedDisplayName,
                            cropVariety = resolvedVariety,
                            plantOverview = resolvedOverview,
                            farmerNotes = cleanNotes,
                            farmId = selectedFarm?.id?.takeIf { it.isNotBlank() },
                            farmName = selectedFarm?.name?.takeIf { it.isNotBlank() },
                            imageBase64 = null,
                            locationLabel = nearbyContext?.locationLabel,
                            latitude = coarseLat,
                            longitude = coarseLon,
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
                            languageCode = language.code,
                            imageIssue = diagnosis.imageIssue.wireName,
                            trustLevel = diagnosis.trustLevel.wireName,
                            candidateDiseases = diagnosis.candidateDiseases.map { it.toWireString() },
                            recommendedProducts = diagnosis.recommendedProducts.map { it.toWireString() },
                            thumbBase64 = encodedThumb,
                            photoHash = photoHash,
                            qualityStatus = qualityResult.status.name
                        )
                        val isNonPlantResult = diagnosis.imageIssue == ImageIssue.NOT_A_PLANT || draftScan.isNonPlant()
                        if (isNonPlantResult) {
                            val nonPlantScan = draftScan.copy(
                                imageBase64 = null,
                                thumbBase64 = null,
                                recoveryProbability = null,
                                imageIssue = ImageIssue.NOT_A_PLANT.wireName
                            )
                            pendingRetrySavePayload = null
                            _followUpParentScan.value = null
                            originalScanByKey[scanCacheKey(nonPlantScan)] = nonPlantScan to diagnosis.agronomistNote
                            _diagnosisState.value = DiagnosisUiState.Success(
                                scan = nonPlantScan,
                                savedToHistory = false,
                                agronomistNote = diagnosis.agronomistNote,
                                saveErrorMessage = null,
                                isRetryingSave = false
                            )
                            if (!isUserOnScanScreen) {
                                notificationHelper?.notifyBackgroundScanCompleted(
                                    scan = nonPlantScan,
                                    language = _currentLanguage.value
                                )
                            }
                            return@launch
                        }
                        val saveResult = repository.saveScan(
                            userId = currentUserId,
                            scan = draftScan,
                            fullImageBase64 = encodedImage
                        )
                        val savedScan = saveResult.getOrNull() ?: draftScan
                        if (savedScan.id.isNotBlank()) {
                            ScanImageCodec.putCachedBitmapForScan(savedScan.id, bitmap)
                        }
                        if (saveResult.isSuccess) {
                            prependScanToPagedLists(savedScan)
                        }
                        if (saveResult.isSuccess && parentId != null && savedScan.id.isNotBlank()) {
                            repository.linkFollowUpScan(currentUserId, parentId, savedScan.id)
                            AnalyticsEvents.logFollowUpAdded()
                            val parentObj = activeParentScan
                            if (parentObj != null) {
                                val prevPct = parentObj.recoveryProbability?.toInt()
                                val currPct = savedScan.recoveryProbability?.toInt()
                                val delta = if (prevPct != null && currPct != null) currPct - prevPct else null
                                val trend = RecoveryTimelineAnalyzer.classifyTrend(parentObj, savedScan, delta)
                                launch(Dispatchers.IO) {
                                    runCatching {
                                        treatmentPlanRepository?.recordFollowUpOutcome(
                                            userId = currentUserId,
                                            parentScanId = parentId,
                                            trend = trend,
                                            newRecoveryPercent = currPct
                                        )
                                    }
                                }
                            }
                        }
                        val saveThrowable = saveResult.exceptionOrNull()
                        val saveErrMsg = if (saveResult.isFailure) {
                            val activeLangForErr = _currentLanguage.value
                            if (saveThrowable != null) {
                                ScanDiagnosticsTracker.updateFirestoreSaveError(
                                    throwable = saveThrowable,
                                    online = networkMonitor.refresh(),
                                    source = effectiveImageSource,
                                    imageSizeBytes = encodedImage?.length?.toLong() ?: 0L
                                )
                            }
                            pendingRetrySavePayload = PendingSaveRetryPayload(
                                scan = draftScan,
                                encodedImage = encodedImage,
                                bitmap = bitmap,
                                parentScan = activeParentScan,
                                source = effectiveImageSource,
                                lastThrowable = saveThrowable
                            )
                            mapFirestoreSaveError(saveThrowable, activeLangForErr)
                        } else {
                            pendingRetrySavePayload = null
                            null
                        }
                        _followUpParentScan.value = null
                        originalScanByKey[scanCacheKey(savedScan)] = savedScan to diagnosis.agronomistNote
                        _diagnosisState.value = DiagnosisUiState.Success(
                            scan = savedScan,
                            savedToHistory = saveResult.isSuccess,
                            agronomistNote = diagnosis.agronomistNote,
                            saveErrorMessage = saveErrMsg,
                            isRetryingSave = false
                        )
                        if (!isUserOnScanScreen) {
                            notificationHelper?.notifyBackgroundScanCompleted(
                                scan = savedScan,
                                language = _currentLanguage.value
                            )
                        }
                        AnalyticsEvents.logScanCompleted(
                            trustLevel = diagnosis.trustLevel.wireName,
                            online = true
                        )
                        val activeLang = _currentLanguage.value
                        if (activeLang != language) {
                            setLanguage(activeLang)
                        }
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Online crop analysis failed; falling back to offline mode automatically", error)
                        ScanDiagnosticsTracker.recordError(
                            throwable = error,
                            online = networkMonitor.refresh(),
                            imageSizeBytes = encodedImage?.length?.toLong() ?: 0L,
                            source = effectiveImageSource,
                            modelUsed = "offline_fallback",
                            executionPath = com.example.data.firebase.AiExecutionPath.NOT_STARTED,
                            limitedUseTokenUsed = true,
                            localizedErrorShown = ""
                        )
                        handleOfflinePreliminaryCheck(
                            bitmap = bitmap,
                            cropType = cropType,
                            cropVariety = cleanVariety,
                            farmerNotes = cleanNotes,
                            selectedFarm = selectedFarm,
                            locationSnapshot = locationSnapshot,
                            language = language,
                            parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() },
                            isAutoFallbackFromOnline = true
                        )
                        AnalyticsEvents.logScanCompleted(
                            trustLevel = "preliminary_offline",
                            online = false
                        )
                        _followUpParentScan.value = null
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error during online crop analysis; falling back to offline mode", e)
                ScanDiagnosticsTracker.recordError(
                    throwable = e,
                    online = networkMonitor.refresh(),
                    imageSizeBytes = 0L,
                    source = effectiveImageSource,
                    modelUsed = "offline_fallback",
                    executionPath = com.example.data.firebase.AiExecutionPath.NOT_STARTED,
                    limitedUseTokenUsed = true,
                    localizedErrorShown = ""
                )
                handleOfflinePreliminaryCheck(
                    bitmap = bitmap,
                    cropType = cropType,
                    cropVariety = cleanVariety,
                    farmerNotes = cleanNotes,
                    selectedFarm = selectedFarm,
                    locationSnapshot = capturedLocationSnapshot,
                    language = language,
                    parentScanId = activeParentScan?.id?.takeIf { it.isNotBlank() },
                    isAutoFallbackFromOnline = true
                )
                AnalyticsEvents.logScanCompleted(
                    trustLevel = "preliminary_offline",
                    online = false
                )
                _followUpParentScan.value = null
            }
        }
    }

    fun retrySaveDiagnosis(language: AppLanguage = _currentLanguage.value) {
        val payload = pendingRetrySavePayload ?: return
        val current = _diagnosisState.value as? DiagnosisUiState.Success ?: return
        if (current.isRetryingSave) return
        _diagnosisState.value = current.copy(isRetryingSave = true)

        viewModelScope.launch {
            val saveResult = repository.saveScan(
                userId = currentUserId,
                scan = payload.scan,
                fullImageBase64 = payload.encodedImage
            )
            if (saveResult.isSuccess) {
                val savedScan = saveResult.getOrNull() ?: payload.scan
                pendingRetrySavePayload = null
                if (savedScan.id.isNotBlank()) {
                    ScanImageCodec.putCachedBitmapForScan(savedScan.id, payload.bitmap)
                }
                prependScanToPagedLists(savedScan)
                val parentObj = payload.parentScan
                val parentId = parentObj?.id?.takeIf { it.isNotBlank() }
                if (parentId != null && savedScan.id.isNotBlank()) {
                    repository.linkFollowUpScan(currentUserId, parentId, savedScan.id)
                    AnalyticsEvents.logFollowUpAdded()
                    val prevPct = parentObj.recoveryProbability?.toInt()
                    val currPct = savedScan.recoveryProbability?.toInt()
                    val delta = if (prevPct != null && currPct != null) currPct - prevPct else null
                    val trend = RecoveryTimelineAnalyzer.classifyTrend(parentObj, savedScan, delta)
                    launch(Dispatchers.IO) {
                        runCatching {
                            treatmentPlanRepository?.recordFollowUpOutcome(
                                userId = currentUserId,
                                parentScanId = parentId,
                                trend = trend,
                                newRecoveryPercent = currPct
                            )
                        }
                    }
                }
                val latest = _diagnosisState.value as? DiagnosisUiState.Success
                if (latest != null) {
                    originalScanByKey[scanCacheKey(savedScan)] = savedScan to latest.agronomistNote
                    _diagnosisState.value = latest.copy(
                        scan = savedScan,
                        savedToHistory = true,
                        saveErrorMessage = null,
                        isRetryingSave = false
                    )
                }
                _syncStatusMessage.value = stringsFor(language).scanSaveSuccessToast
            } else {
                val err = saveResult.exceptionOrNull()
                if (err != null) {
                    ScanDiagnosticsTracker.updateFirestoreSaveError(
                        throwable = err,
                        online = networkMonitor.refresh(),
                        source = payload.source,
                        imageSizeBytes = payload.encodedImage?.length?.toLong() ?: 0L
                    )
                }
                pendingRetrySavePayload = payload.copy(lastThrowable = err)
                val latest = _diagnosisState.value as? DiagnosisUiState.Success
                if (latest != null) {
                    _diagnosisState.value = latest.copy(
                        savedToHistory = false,
                        saveErrorMessage = mapFirestoreSaveError(err, _currentLanguage.value),
                        isRetryingSave = false
                    )
                }
            }
        }
    }

    private fun mapFirestoreSaveError(error: Throwable?, language: AppLanguage): String {
        val strings = stringsFor(language)
        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val msg = error?.message.orEmpty().lowercase()
        return if (firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            firestoreEx?.code == FirebaseFirestoreException.Code.INVALID_ARGUMENT ||
            firestoreEx?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ||
            msg.contains("permission_denied") ||
            msg.contains("permission denied")
        ) {
            strings.scanSavePermissionDeniedDesc
        } else {
            strings.scanSaveGenericDesc
        }
    }

    private suspend fun findRecentDuplicateScan(
        photoHash: String,
        cropType: CropType
    ): Pair<ScanRecord, Int>? {
        val cutoffMs = System.currentTimeMillis() - PerceptualPhotoHash.DUPLICATE_WINDOW_MS
        val cached = withContext(Dispatchers.IO) {
            appContext?.let { ctx ->
                runCatching {
                    HealthyCroppingDatabase.getInstance(ctx).scanCacheDao()
                        .getRecentScansWithHash(currentUserId, cutoffMs)
                        .map { it.toDomain() }
                }.getOrDefault(emptyList())
            }.orEmpty()
        }
        val inMemory = (scansState.value as? UiState.Success)?.data.orEmpty()
            .filter { scan ->
                !scan.photoHash.isNullOrBlank() &&
                    (scan.createdAt?.toDate()?.time ?: 0L) >= cutoffMs
            }
        val combined = (cached + inMemory).distinctBy { it.id.ifBlank { it.photoHash ?: "" } }
        var bestMatch: Pair<ScanRecord, Int>? = null
        for (candidate in combined) {
            val candidateCrop = candidate.cropEnum()
            val sameCrop = cropType == CropType.AUTO || candidateCrop == cropType
            if (!sameCrop) continue
            val dist = PerceptualPhotoHash.hammingDistance(photoHash, candidate.photoHash)
            if (dist <= PerceptualPhotoHash.DEFAULT_MAX_HAMMING_DISTANCE &&
                (bestMatch == null || dist < bestMatch.second)
            ) {
                bestMatch = candidate to dist
            }
        }
        return bestMatch
    }

    private suspend fun runOfflineDemoCropDiagnosis(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        language: AppLanguage,
        photoHash: String?,
        parentScanId: String?
    ) {
        val rcSnapshot = remoteConfigRepository.current()
        val (report, thumbBase64) = coroutineScope {
            val reportDeferred = async {
                offlineAnalyzer.analyze(
                    bitmap = bitmap,
                    cropType = cropType,
                    cropVariety = cropVariety,
                    farmerNotes = farmerNotes,
                    blurMin = rcSnapshot.blurMin,
                    qualityConfig = rcSnapshot.toImageQualityConfig(),
                    alwaysGenerateResult = true
                )
            }
            val thumbDeferred = async(Dispatchers.Default) {
                runCatching { ScanImageCodec.encodeThumbnailBase64(bitmap) }.getOrNull()
            }
            reportDeferred.await() to thumbDeferred.await()
        }

        val bundle = OfflineDiagnosisDemoMapper.buildDemoScan(
            report = report,
            requestedCrop = cropType,
            cropVariety = cropVariety,
            farmerNotes = farmerNotes,
            selectedFarm = selectedFarm,
            language = language,
            userId = currentUserId,
            photoHash = photoHash,
            thumbBase64 = thumbBase64,
            parentScanId = parentScanId
        )

        val scan = bundle.scan
        ScanImageCodec.putCachedBitmapForScan(scan.id, bitmap)
        val cacheKey = scanCacheKey(scan)
        originalScanByKey[cacheKey] = scan to bundle.agronomistNote
        translationCache["$cacheKey:${bundle.alternateLanguage.code}"] = bundle.alternateTranslation
        pendingRetrySavePayload = null
        _followUpParentScan.value = null
        _diagnosisState.value = DiagnosisUiState.Success(
            scan = scan,
            savedToHistory = false,
            agronomistNote = bundle.agronomistNote,
            saveErrorMessage = null,
            isRetryingSave = false
        )
        if (!isUserOnScanScreen) {
            notificationHelper?.notifyBackgroundScanCompleted(
                scan = scan,
                language = _currentLanguage.value
            )
        }
        AnalyticsEvents.logScanCompleted(
            trustLevel = scan.trustLevel,
            online = false
        )
        val activeLang = _currentLanguage.value
        if (activeLang != language) {
            setLanguage(activeLang)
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
        parentScanId: String? = null,
        isAutoFallbackFromOnline: Boolean = false
    ) {
        lastOfflineBitmap = bitmap
        val rcSnapshot = remoteConfigRepository.current()
        val report = offlineAnalyzer.analyze(
            bitmap = bitmap,
            cropType = cropType,
            cropVariety = cropVariety,
            farmerNotes = farmerNotes,
            blurMin = rcSnapshot.blurMin,
            qualityConfig = rcSnapshot.toImageQualityConfig(),
            alwaysGenerateResult = true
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
            savedLocally = queuedItem != null,
            isAutoFallbackFromOnline = isAutoFallbackFromOnline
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
            val rcSnapshot = remoteConfigRepository.current()
            val updatedReport = offlineAnalyzer.analyze(
                bitmap = bmp,
                cropType = suggestedCrop,
                cropVariety = current.report.cropVariety,
                farmerNotes = current.report.farmerNotes,
                symptomAnswers = current.report.symptomAnswers,
                blurMin = rcSnapshot.blurMin,
                qualityConfig = rcSnapshot.toImageQualityConfig(),
                alwaysGenerateResult = current.isAutoFallbackFromOnline || current.report.alwaysGenerateResult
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
                    val encodedThumb = withContext(Dispatchers.Default) {
                        ScanImageCodec.encodeThumbnailBase64(bitmap)
                    }
                    val itemPhotoHash = withContext(Dispatchers.Default) {
                        runCatching { PerceptualPhotoHash.computeDHashHex(bitmap) }.getOrNull()
                    }
                    val itemFarm = knownFarms.firstOrNull { it.id == item.farmId }
                    val result = diagnoseWithTransientRetry(
                        bitmap = bitmap,
                        cropType = item.cropType,
                        cropVariety = item.cropVariety,
                        farmerNotes = item.farmerNotes,
                        language = itemLang,
                        nearbyContext = nearbyContext,
                        parentScan = itemParentScan,
                        farmContext = itemFarm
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
                            val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(
                                nearbyContext.latitude,
                                nearbyContext.longitude
                            )
                            val itemQualityStatus = diagnosis.qualityResult?.status?.name ?: withContext(Dispatchers.Default) {
                                ImageQualityAnalyzer.analyzeBitmap(
                                    bitmap,
                                    remoteConfigRepository.current().toImageQualityConfig()
                                ).status.name
                            }
                            val draftScan = ScanRecord(
                                userId = currentUserId,
                                cropType = resolvedCrop.wireName,
                                cropDisplayName = resolvedDisplayName,
                                cropVariety = resolvedVariety,
                                plantOverview = resolvedOverview,
                                farmerNotes = item.farmerNotes,
                                farmId = item.farmId,
                                farmName = item.farmName,
                                imageBase64 = null,
                                locationLabel = nearbyContext.locationLabel,
                                latitude = coarseLat,
                                longitude = coarseLon,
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
                                languageCode = itemLang.code,
                                imageIssue = diagnosis.imageIssue.wireName,
                                trustLevel = diagnosis.trustLevel.wireName,
                                candidateDiseases = diagnosis.candidateDiseases.map { it.toWireString() },
                                recommendedProducts = diagnosis.recommendedProducts.map { it.toWireString() },
                                thumbBase64 = encodedThumb,
                                photoHash = itemPhotoHash,
                                qualityStatus = itemQualityStatus
                            )
                            val isNonPlantItem = diagnosis.imageIssue == ImageIssue.NOT_A_PLANT || draftScan.isNonPlant()
                            if (isNonPlantItem) {
                                val nonPlantScan = draftScan.copy(
                                    imageBase64 = null,
                                    thumbBase64 = null,
                                    recoveryProbability = null,
                                    imageIssue = ImageIssue.NOT_A_PLANT.wireName
                                )
                                pendingQueue.remove(item.id)
                                val currentDiag = _diagnosisState.value
                                if (currentDiag is DiagnosisUiState.OfflineQueued &&
                                    currentDiag.pendingItemId == item.id
                                ) {
                                    originalScanByKey[scanCacheKey(nonPlantScan)] = nonPlantScan to diagnosis.agronomistNote
                                    _diagnosisState.value = DiagnosisUiState.Success(
                                        scan = nonPlantScan,
                                        savedToHistory = false,
                                        agronomistNote = diagnosis.agronomistNote
                                    )
                                }
                                continue
                            }
                            val saveResult = repository.saveScan(
                                userId = currentUserId,
                                scan = draftScan,
                                fullImageBase64 = encodedImage
                            )
                            if (saveResult.isSuccess) {
                                val savedScan = saveResult.getOrNull() ?: draftScan
                                ScanImageCodec.putCachedBitmapForScan(savedScan.id, bitmap)
                                prependScanToPagedLists(savedScan)
                                if (!item.parentScanId.isNullOrBlank() && savedScan.id.isNotBlank()) {
                                    repository.linkFollowUpScan(currentUserId, item.parentScanId, savedScan.id)
                                    val pScan = itemParentScan
                                    if (pScan != null) {
                                        val prevPct = pScan.recoveryProbability?.toInt()
                                        val currPct = savedScan.recoveryProbability?.toInt()
                                        val delta = if (prevPct != null && currPct != null) currPct - prevPct else null
                                        val trend = RecoveryTimelineAnalyzer.classifyTrend(pScan, savedScan, delta)
                                        runCatching {
                                            treatmentPlanRepository?.recordFollowUpOutcome(
                                                userId = currentUserId,
                                                parentScanId = item.parentScanId,
                                                trend = trend,
                                                newRecoveryPercent = currPct
                                            )
                                        }
                                    }
                                }
                                pendingQueue.remove(item.id)
                                syncedRecords.add(savedScan)
                                val currentDiag = _diagnosisState.value
                                if (currentDiag is DiagnosisUiState.OfflineQueued &&
                                    currentDiag.pendingItemId == item.id
                                ) {
                                    originalScanByKey[scanCacheKey(savedScan)] = savedScan to diagnosis.agronomistNote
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
                runCatching { treatmentPlanRepository?.syncWithFirestore(currentUserId) }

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
        parentScan: ScanRecord? = null,
        farmContext: FarmRecord? = null
    ): Result<CropDiagnosisResult> {
        val first = aiRepository.diagnoseCropImage(
            bitmap = bitmap,
            cropType = cropType,
            cropVariety = cropVariety,
            farmerNotes = farmerNotes,
            language = language,
            nearbyContext = nearbyContext,
            parentScan = parentScan,
            farmContext = farmContext,
            imageSource = ScanImageSource.OFFLINE_SYNC,
            isOnlineHint = true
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
                    parentScan = parentScan,
                    farmContext = farmContext,
                    imageSource = ScanImageSource.OFFLINE_SYNC,
                    isOnlineHint = true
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
                    message = aiRepository.resolveUserFacingErrorMessage(e, language),
                    requiresReauth = CropAiRepository.isAuthExpiredError(e)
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
        saveFarm(
            existingId = existingId,
            name = name,
            location = location,
            primaryCrop = primaryCrop,
            plotCount = plotCount,
            notes = notes,
            growthStage = GrowthStage.UNKNOWN,
            areaValue = null,
            areaUnit = AreaUnit.SHOTOK,
            plantingDateEpochMs = null,
            expectedHarvestDateEpochMs = null,
            weatherAlertsMuted = null,
            onComplete = onComplete
        )
    }

    fun saveFarm(
        existingId: String?,
        name: String,
        location: String,
        primaryCrop: CropType,
        plotCount: Int,
        notes: String,
        growthStage: GrowthStage = GrowthStage.UNKNOWN,
        areaValue: Double? = null,
        areaUnit: AreaUnit = AreaUnit.SHOTOK,
        plantingDateEpochMs: Long? = null,
        expectedHarvestDateEpochMs: Long? = null,
        weatherAlertsMuted: Boolean? = null,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val existingFarm = existingId?.let { id ->
                (farmsState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
            }
            val resolvedStage = if (growthStage == GrowthStage.UNKNOWN && existingFarm != null) {
                existingFarm.growthStageEnum()
            } else {
                growthStage
            }
            val record = FarmRecord(
                id = existingId.orEmpty(),
                userId = currentUserId,
                name = name.trim(),
                location = location.trim(),
                primaryCrop = primaryCrop.wireName,
                plotCount = plotCount.toLong().coerceIn(1L, 100L),
                notes = notes.trim(),
                growthStage = resolvedStage.wireName,
                areaValue = areaValue,
                areaUnit = if (areaValue != null && areaValue > 0.0) areaUnit.wireName else null,
                plantingDateEpochMs = plantingDateEpochMs,
                expectedHarvestDateEpochMs = expectedHarvestDateEpochMs,
                weatherAlertsMuted = weatherAlertsMuted ?: existingFarm?.weatherAlertsMuted ?: false
            )
            val result = if (existingId.isNullOrBlank()) {
                repository.addFarm(currentUserId, record)
            } else {
                repository.updateFarm(currentUserId, record)
            }
            result.fold(
                onSuccess = {
                    if (networkMonitor.refresh()) {
                        refreshWeather(_currentLanguage.value, forceRefresh = true)
                        refreshFarmWeatherAlerts(_currentLanguage.value)
                    }
                    onComplete()
                },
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
                onSuccess = {
                    _historyPageScans.value = _historyPageScans.value?.filterNot { it.id == scanId }
                    _farmsStripScans.value = _farmsStripScans.value?.filterNot { it.id == scanId }
                    _historySearchResults.value = _historySearchResults.value?.filterNot { it.id == scanId }
                    onDeleted()
                },
                onFailure = { e -> _actionError.value = e.localizedMessage }
            )
        }
    }

    suspend fun loadFullScanPhotoBitmap(scan: ScanRecord): Bitmap? =
        repository.loadFullScanBitmap(currentUserId, scan, appContext)

    private fun triggerLegacyMediaMigration() {
        if (migrationJob?.isActive == true || activeSessionCancelled.value) return
        migrationJob = viewModelScope.launch(Dispatchers.IO) {
            repository.migrateLegacyScansIfNeeded(currentUserId, languageRepository, appContext)
        }
    }

    private fun prependScanToPagedLists(savedScan: ScanRecord) {
        if (savedScan.id.isBlank()) return
        _historyPageScans.value?.let { current ->
            if (historyStatusFilter == null || savedScan.statusEnum() == historyStatusFilter) {
                _historyPageScans.value = listOf(savedScan) + current.filterNot { it.id == savedScan.id }
            }
        }
        _farmsStripScans.value?.let { current ->
            _farmsStripScans.value = listOf(savedScan) + current.filterNot { it.id == savedScan.id }
        }
    }

    fun loadHistoryInitial(force: Boolean = false) {
        if (activeSessionCancelled.value) return
        if (!force && (_historyPageScans.value != null || historyPageJob?.isActive == true)) return
        historyPageJob?.cancel()
        historyPageJob = viewModelScope.launch {
            historyLastCursor = null
            _historyIsLoadingMore.value = true
            val res = repository.fetchScansPage(
                userId = currentUserId,
                statusFilter = historyStatusFilter,
                limitCount = 30,
                startAfterDoc = null
            )
            res.onSuccess { page ->
                _historyPageScans.value = page.scans
                historyLastCursor = page.lastCursor
                _historyHasMore.value = page.hasMore
            }
            _historyIsLoadingMore.value = false
        }
    }

    fun loadHistoryNextPage() {
        if (activeSessionCancelled.value || _historyIsLoadingMore.value || !_historyHasMore.value) return
        val cursor = historyLastCursor ?: return
        historyPageJob = viewModelScope.launch {
            _historyIsLoadingMore.value = true
            val res = repository.fetchScansPage(
                userId = currentUserId,
                statusFilter = historyStatusFilter,
                limitCount = 30,
                startAfterDoc = cursor
            )
            res.onSuccess { page ->
                val existing = _historyPageScans.value.orEmpty()
                val seen = existing.mapTo(HashSet()) { it.id }
                _historyPageScans.value = existing + page.scans.filter { it.id !in seen }
                historyLastCursor = page.lastCursor
                _historyHasMore.value = page.hasMore
            }
            _historyIsLoadingMore.value = false
        }
    }

    fun setHistoryFilter(status: HealthStatus?) {
        val changed = historyStatusFilter != status
        historyStatusFilter = status
        if (changed || _historyPageScans.value == null) {
            loadHistoryInitial(force = true)
        }
    }

    fun setHistorySearchQuery(query: String) {
        historySearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _historySearchResults.value = null
            return
        }
        historySearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(150L)
            val cachedMatches = repository.searchCachedScans(currentUserId, trimmed)
            val fallbackLocal = (_historyPageScans.value ?: (scansState.value as? UiState.Success)?.data.orEmpty())
                .filter { scan ->
                    scan.diseaseName.contains(trimmed, ignoreCase = true) ||
                        scan.cropDisplayName.contains(trimmed, ignoreCase = true) ||
                        (scan.cropVariety?.contains(trimmed, ignoreCase = true) == true) ||
                        (scan.farmName?.contains(trimmed, ignoreCase = true) == true) ||
                        (scan.locationLabel?.contains(trimmed, ignoreCase = true) == true) ||
                        scan.scientificName.contains(trimmed, ignoreCase = true) ||
                        scan.summary.contains(trimmed, ignoreCase = true)
                }
            val merged = (cachedMatches + fallbackLocal).distinctBy { it.id.ifBlank { it.hashCode().toString() } }
            _historySearchResults.value = merged
        }
    }

    fun loadFarmsStripInitial(force: Boolean = false) {
        if (activeSessionCancelled.value) return
        if (!force && (_farmsStripScans.value != null || farmsStripJob?.isActive == true)) return
        farmsStripJob?.cancel()
        farmsStripJob = viewModelScope.launch {
            farmsStripLastCursor = null
            _farmsStripIsLoadingMore.value = true
            val res = repository.fetchScansPage(
                userId = currentUserId,
                statusFilter = null,
                limitCount = 20,
                startAfterDoc = null
            )
            res.onSuccess { page ->
                _farmsStripScans.value = page.scans
                farmsStripLastCursor = page.lastCursor
                _farmsStripHasMore.value = page.hasMore
            }
            _farmsStripIsLoadingMore.value = false
        }
    }

    fun loadMoreFarmsStripScans() {
        if (activeSessionCancelled.value || _farmsStripIsLoadingMore.value || !_farmsStripHasMore.value) return
        val cursor = farmsStripLastCursor ?: return
        farmsStripJob = viewModelScope.launch {
            _farmsStripIsLoadingMore.value = true
            val res = repository.fetchScansPage(
                userId = currentUserId,
                statusFilter = null,
                limitCount = 20,
                startAfterDoc = cursor
            )
            res.onSuccess { page ->
                val existing = _farmsStripScans.value.orEmpty()
                val seen = existing.mapTo(HashSet()) { it.id }
                _farmsStripScans.value = existing + page.scans.filter { it.id !in seen }
                farmsStripLastCursor = page.lastCursor
                _farmsStripHasMore.value = page.hasMore
            }
            _farmsStripIsLoadingMore.value = false
        }
    }

    fun openAccountDeletionDialog() {
        _accountDeletionState.value = AccountDeletionUiState.Confirming
    }

    fun dismissAccountDeletionDialog() {
        if (_accountDeletionState.value is AccountDeletionUiState.InProgress) return
        viewModelScope.launch {
            runCatching { languageRepository?.setPendingAccountDeletionUid(null) }
        }
        _accountDeletionState.value = AccountDeletionUiState.Idle
    }

    fun deleteAccountAndData(
        context: Context,
        credentialManager: CredentialManager,
        language: AppLanguage
    ) {
        val strings = stringsFor(language)
        if (_accountDeletionState.value is AccountDeletionUiState.InProgress) return

        viewModelScope.launch {
            // 1. Connectivity gate
            if (!networkMonitor.refresh()) {
                _accountDeletionState.value = AccountDeletionUiState.Error(strings.accountDeleteOfflineError)
                return@launch
            }

            // 2. Re-authenticate with Google before touching cloud/auth
            _accountDeletionState.value = AccountDeletionUiState.InProgress(strings.accountDeleteStepReauth)
            val reauthRes = reauthenticateGoogleUser(context, credentialManager)
            if (reauthRes.isFailure) {
                val msg = reauthRes.exceptionOrNull()?.localizedMessage
                    ?.takeIf { it.isNotBlank() }
                    ?: strings.accountDeleteFailedHint
                _accountDeletionState.value = AccountDeletionUiState.Error(msg)
                return@launch
            }

            // Mark resumable deletion checkpoint
            runCatching { languageRepository?.setPendingAccountDeletionUid(currentUserId) }

            // 3. Stop Firestore listeners & active ViewModel work
            activeSessionCancelled.value = true
            cancelAllUserJobs()

            // 4. Cancel alarms & WorkManager background jobs
            _accountDeletionState.value = AccountDeletionUiState.InProgress(strings.accountDeleteStepLocal)
            runCatching { reminderRepository?.cancelAllAlarmsAndClearUser(currentUserId) }
            val workCtx = appContext ?: context.applicationContext
            runCatching {
                withContext(Dispatchers.IO) {
                    WorkManager.getInstance(workCtx).cancelAllWork().result.get()
                }
            }

            // 5. Delete Firestore data in batches <= 500 (/farms, /scans + /media, /reminders, /plans, /feedback, /users/{uid})
            _accountDeletionState.value = AccountDeletionUiState.InProgress(strings.accountDeleteStepCloud)
            val cloudDeleteResult = repository.deleteAllUserFirestoreData(currentUserId, maxOpsPerBatch = 450)
            if (cloudDeleteResult.isFailure) {
                // Resumable: keep Auth account intact & restore listeners so user can retry safely
                activeSessionCancelled.value = false
                retryLoadData()
                _accountDeletionState.value = AccountDeletionUiState.Error(
                    cloudDeleteResult.exceptionOrNull()?.localizedMessage ?: strings.accountDeleteFailedHint
                )
                return@launch
            }

            // 6. Clear Room, PendingScanQueue, cached images, translation cache, and user DataStore keys (keep language)
            _accountDeletionState.value = AccountDeletionUiState.InProgress(strings.accountDeleteStepLocal)
            withContext(NonCancellable) {
                runCatching { treatmentPlanRepository?.clearLocalForUser(currentUserId) }
                runCatching {
                    val roomDb = HealthyCroppingDatabase.getInstance(workCtx)
                    roomDb.scanCacheDao().deleteAllForUser(currentUserId)
                    roomDb.farmCacheDao().deleteAllForUser(currentUserId)
                    roomDb.careReminderDao().deleteAllForUser(currentUserId)
                    roomDb.nearbyAgroCacheDao().deleteAllForUser(currentUserId)
                    roomDb.treatmentPlanDao().deleteAllForUser(currentUserId)
                    roomDb.farmWeatherCacheDao().deleteAllForUser(currentUserId)
                }
                runCatching { pendingQueue.clearForUser(currentUserId) }
                runCatching { ScanImageCodec.clearAllCaches(workCtx) }
                translationCache.clear()
                originalScanByKey.clear()
                originalComparisonByKey.clear()
                runCatching { languageRepository?.clearUserDataKeepingLanguage() }
                runCatching { ConsentTelemetryController.sync(workCtx, ConsentState()) }
            }

            // 7. Delete FirebaseAuth user ONLY AFTER all cloud & local data deletion succeeded
            _accountDeletionState.value = AccountDeletionUiState.InProgress(strings.accountDeleteStepAuth)
            val authDeleteRes = runCatching {
                withContext(NonCancellable) {
                    Firebase.auth.currentUser?.delete()?.await()
                }
            }
            if (authDeleteRes.isFailure) {
                activeSessionCancelled.value = false
                _accountDeletionState.value = AccountDeletionUiState.Error(
                    authDeleteRes.exceptionOrNull()?.localizedMessage ?: strings.accountDeleteFailedHint
                )
                return@launch
            }

            // 8. Clear CredentialManager state (FirebaseAuth authStateListener transitions to AuthScreen)
            withContext(NonCancellable) {
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            }
            _accountDeletionState.value = AccountDeletionUiState.Idle
        }
    }

    private fun cancelAllUserJobs() {
        analyzeJob?.cancel()
        followUpJob?.cancel()
        retrySyncJob?.cancel()
        beforeAfterLoadJob?.cancel()
        beforeAfterCompareJob?.cancel()
        translateActiveJob?.cancel()
        translateHistoryJob?.cancel()
        preloadNearbyJob?.cancel()
        nearbySearchJob?.cancel()
        weatherJob?.cancel()
        migrationJob?.cancel()
        historyPageJob?.cancel()
        farmsStripJob?.cancel()
        historySearchJob?.cancel()
    }

    fun retryLoadData() {
        activeSessionCancelled.value = false
        retryTrigger.value += 1
        loadHistoryInitial(force = true)
        loadFarmsStripInitial(force = true)
    }

    fun setUserOnScanScreen(onScan: Boolean) {
        isUserOnScanScreen = onScan
    }

    fun completeOnboarding(districtUpazila: String, preferredCrops: Set<String>) {
        val cleanDistrict = districtUpazila.trim()
        val cleanCrops = preferredCrops.filter { it.isNotBlank() }.toSet()
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.saveUserPreferences(cleanDistrict, cleanCrops)
                languageRepository.setOnboardingCompleted(true)
            } else {
                fallbackDistrictUpazila.value = cleanDistrict
                fallbackPreferredCrops.value = cleanCrops
                fallbackOnboardingCompleted.value = true
            }
            if (cleanDistrict.isNotBlank() && networkMonitor.refresh()) {
                refreshWeather(_currentLanguage.value, forceRefresh = true)
            }
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.setOnboardingCompleted(true)
            } else {
                fallbackOnboardingCompleted.value = true
            }
        }
    }

    fun markCameraRationaleShown() {
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.markCameraRationaleShown()
            } else {
                fallbackCameraRationaleShown.value = true
            }
        }
    }

    fun markNotificationRationaleShown() {
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.markNotificationRationaleShown()
            } else {
                fallbackNotificationRationaleShown.value = true
            }
        }
    }

    fun onUnifiedNotificationsGranted(language: AppLanguage = _currentLanguage.value) {
        viewModelScope.launch {
            if (languageRepository != null) {
                languageRepository.setNotificationsUnifiedEnabled(true)
            } else {
                fallbackNotificationsUnifiedEnabled.value = true
                fallbackNotificationRationaleShown.value = true
            }
            val ctx = appContext ?: return@launch
            runCatching {
                val helper = com.example.notifications.ScanNotificationHelper(ctx)
                helper.ensureChannel(language)
                com.example.data.weather.WeatherAlertWorker.enqueueDaily(ctx)
            }
            _weatherUiState.value.report?.let { report ->
                maybeNotifyLiveWeatherRisk(report, language)
            }
        }
    }

    fun loadAgriFeed(language: AppLanguage = _currentLanguage.value, forceRefresh: Boolean = false) {
        if (feedLoadJob?.isActive == true && !forceRefresh) return
        feedLoadJob?.cancel()
        feedLoadJob = viewModelScope.launch {
            val current = _agriFeedUiState.value
            _agriFeedUiState.value = current.copy(
                isLoading = current.articles.isEmpty() && !forceRefresh,
                isRefreshing = forceRefresh || current.articles.isNotEmpty(),
                errorMessage = null
            )
            val result = agriFeedRepository.loadFeed(language = language, forceRefresh = forceRefresh)
            val banner = AgriFeedRepository.buildRiskBannerFromWeather(_weatherUiState.value.report, language)
            _agriFeedUiState.value = _agriFeedUiState.value.copy(
                articles = result.articles,
                riskBanner = banner,
                isLoading = false,
                isRefreshing = false,
                isFromCache = result.fromCache,
                lastUpdatedEpochMs = result.fetchedAtEpochMs,
                errorMessage = result.errorMessage
            )
        }
    }

    fun selectFeedCategory(category: FeedCategory) {
        _agriFeedUiState.value = _agriFeedUiState.value.copy(selectedCategory = category)
    }

    fun updateFeedSearchQuery(query: String) {
        _agriFeedUiState.value = _agriFeedUiState.value.copy(searchQuery = query)
    }

    fun toggleFeedSavedFilter() {
        _agriFeedUiState.value = _agriFeedUiState.value.copy(
            savedOnly = !_agriFeedUiState.value.savedOnly
        )
    }

    fun toggleFeedLike(articleId: String) {
        viewModelScope.launch {
            val repo = languageRepository
            if (repo != null) {
                repo.toggleFeedLike(articleId)
            } else {
                val cur = _agriFeedUiState.value.likedIds.toMutableSet()
                if (!cur.add(articleId)) cur.remove(articleId)
                _agriFeedUiState.value = _agriFeedUiState.value.copy(likedIds = cur)
            }
        }
    }

    fun toggleFeedBookmark(articleId: String) {
        viewModelScope.launch {
            val repo = languageRepository
            if (repo != null) {
                repo.toggleFeedBookmark(articleId)
            } else {
                val cur = _agriFeedUiState.value.bookmarkedIds.toMutableSet()
                if (!cur.add(articleId)) cur.remove(articleId)
                _agriFeedUiState.value = _agriFeedUiState.value.copy(bookmarkedIds = cur)
            }
        }
    }

    fun markAllFeedArticlesSeen() {
        val ids = _agriFeedUiState.value.articles.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val repo = languageRepository
            if (repo != null) {
                repo.markFeedArticlesSeen(ids)
            } else {
                _agriFeedUiState.value = _agriFeedUiState.value.copy(
                    seenIds = _agriFeedUiState.value.seenIds + ids
                )
            }
        }
    }

    private fun syncFeedRiskBanner(report: com.example.data.weather.WeatherReport, language: AppLanguage) {
        val banner = AgriFeedRepository.buildRiskBannerFromWeather(report, language)
        _agriFeedUiState.value = _agriFeedUiState.value.copy(riskBanner = banner)
        if (banner != null) {
            viewModelScope.launch {
                maybeNotifyLiveWeatherRisk(report, language)
            }
        }
    }

    private suspend fun maybeNotifyLiveWeatherRisk(
        report: com.example.data.weather.WeatherReport,
        language: AppLanguage
    ) {
        val ctx = appContext ?: return
        val banner = AgriFeedRepository.buildRiskBannerFromWeather(report, language) ?: return
        val helper = com.example.notifications.ScanNotificationHelper(ctx)
        if (!helper.hasNotificationPermission()) return
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())
        val alertKey = "$dayKey:${banner.id}"
        val lastKey = languageRepository?.getLastFeedRiskAlertKey()
        if (lastKey == alertKey) return
        languageRepository?.setLastFeedRiskAlertKey(alertKey)
        helper.notifyFeedRiskAlert(
            alertId = banner.id,
            title = banner.title,
            body = "${banner.detail} • ${stringsFor(language).weatherAlertBodyHint}",
            isHighRisk = banner.riskLevel == com.example.data.weather.WeatherRiskLevel.HIGH,
            language = language
        )
    }

    fun observeCheckedActionSteps(scanId: String): StateFlow<Set<Int>> {
        val key = scanId.ifBlank { "_transient" }
        return checkedStepsFlows.getOrPut(key) {
            val repo = languageRepository
            if (repo != null) {
                repo.checkedActionsForScanFlow(key).stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = emptySet()
                )
            } else {
                fallbackCheckedStepsByScan.getOrPut(key) { MutableStateFlow(emptySet()) }.asStateFlow()
            }
        }
    }

    fun toggleActionStepDone(scanId: String, stepIndex: Int) {
        val key = scanId.ifBlank { "_transient" }
        viewModelScope.launch {
            val repo = languageRepository
            if (repo != null) {
                repo.toggleActionStepDone(key, stepIndex)
            } else {
                val flow = fallbackCheckedStepsByScan.getOrPut(key) { MutableStateFlow(emptySet()) }
                val cur = flow.value.toMutableSet()
                if (!cur.add(stepIndex)) cur.remove(stepIndex)
                flow.value = cur
            }
        }
    }

    /**
     * Checks immediately after camera capture OR gallery selection whether the image shows a plant.
     * Runs 100% offline via bundled ML Kit Image Labeling + ImageQualityAnalyzer fallback:
     * - Definite plants or definite non-plants return instantly (~100 ms) offline & online.
     * - Ambiguous photos (e.g., green fabric, pale produce) escalate to fast online Gemini Flash-Lite
     *   when connected, otherwise fall back cleanly to the local verdict.
     */
    suspend fun checkPhotoIsPlant(
        bitmap: Bitmap,
        language: AppLanguage = _currentLanguage.value
    ): PlantCheckResult {
        val rc = remoteConfigRepository.current()
        val offlineResult = OfflinePlantDetector.detect(
            bitmap = bitmap,
            language = language,
            qualityConfig = rc.toImageQualityConfig()
        )

        val isOnline = networkMonitor.refresh()
        val confidentOfflineMl = offlineResult.usedMlKit && offlineResult.confidencePercent >= 72
        when (offlineResult.decision) {
            OfflinePlantDecision.DEFINITE_NOT_PLANT -> {
                if (confidentOfflineMl || !isOnline) {
                    return PlantCheckResult(
                        isPlant = false,
                        confidencePercent = offlineResult.confidencePercent,
                        detectedObject = offlineResult.detectedObject,
                        usedOnlineCheck = false
                    )
                }
            }
            OfflinePlantDecision.DEFINITE_PLANT -> {
                if (confidentOfflineMl || !isOnline) {
                    return PlantCheckResult(
                        isPlant = true,
                        confidencePercent = offlineResult.confidencePercent,
                        detectedObject = offlineResult.detectedObject,
                        usedOnlineCheck = false
                    )
                }
            }
            OfflinePlantDecision.UNCERTAIN -> Unit
        }

        if (isOnline) {
            val aiResult = aiRepository.checkIsPlant(bitmap, language)
            if (aiResult != null) {
                return aiResult
            }
        }

        return PlantCheckResult(
            isPlant = offlineResult.decision != OfflinePlantDecision.DEFINITE_NOT_PLANT,
            confidencePercent = offlineResult.confidencePercent,
            detectedObject = offlineResult.detectedObject,
            usedOnlineCheck = false
        )
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
