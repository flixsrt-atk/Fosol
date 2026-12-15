package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.core.content.ContextCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.analytics.AnalyticsEvents
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.warmUpAppCheck
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.ScanRecord
import com.example.data.offline.ClassifierEvalReport
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineClassifierEvalHarness
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.PendingScanQueue
import com.example.data.play.AppUpdatePromptAction
import com.example.data.play.AppUpdateSnapshot
import com.example.data.play.InAppUpdateCoordinator
import com.example.data.repository.AppThemePreference
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ReminderRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.TreatmentPlanRepository
import com.example.data.units.LocalUnitSettings
import com.example.data.weather.WeatherAlertWorker
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.components.AppBottomNavigationBar
import com.example.ui.components.AppNavigationRail
import com.example.ui.components.ConnectivityStatusStrip
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LocalUnitsSettingsDialog
import com.example.ui.components.NAV_ROUTE_FARMS_GUIDE
import com.example.ui.components.NAV_ROUTE_FARMS_GUIDE_PATTERN
import com.example.ui.components.NAV_ROUTE_HISTORY
import com.example.ui.components.NAV_ROUTE_HOME
import com.example.ui.components.NAV_ROUTE_NEARBY
import com.example.ui.components.NAV_ROUTE_SCAN
import com.example.ui.components.NetworkStatusPill
import com.example.ui.components.QuickReminderScanPickerDialog
import com.example.ui.components.ReminderHubSheet
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.ThemePickerDialog
import com.example.ui.components.buildAppNavTabs
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.AppIcons
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.resolveEffectiveThemePreference
import com.example.ui.viewmodel.AccountDeletionUiState
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ROUTE_HOME = NAV_ROUTE_HOME
private const val ROUTE_SCAN = NAV_ROUTE_SCAN
private const val ROUTE_HISTORY = NAV_ROUTE_HISTORY
private const val ROUTE_FARMS_GUIDE = NAV_ROUTE_FARMS_GUIDE
private const val ROUTE_FARMS_GUIDE_PATTERN = NAV_ROUTE_FARMS_GUIDE_PATTERN
private const val ROUTE_NEARBY = NAV_ROUTE_NEARBY

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    private var openHistoryFlag by mutableStateOf(false)
    private var openScanId by mutableStateOf<String?>(null)
    private var followUpScanIdExtra by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        consumeNotificationExtras(intent)

        setContent {
            val appCtx = applicationContext
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    warmUpAppCheck(appCtx)
                    val remoteConfig = RemoteConfigRepository.shared()
                    remoteConfig.fetchAndActivateNonBlocking()
                    remoteConfig.startRealtimeUpdates()
                }
            }
            HealthyCroppingRoot(
                pendingOpenHistory = openHistoryFlag,
                pendingOpenScanId = openScanId,
                pendingFollowUpScanId = followUpScanIdExtra,
                onConsumeNotificationOpen = {
                    openHistoryFlag = false
                    openScanId = null
                },
                onConsumeFollowUpOpen = {
                    followUpScanIdExtra = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        consumeNotificationExtras(intent)
    }

    private fun consumeNotificationExtras(intent: Intent?) {
        if (intent == null) return
        val followUpParentId = intent.getStringExtra(ScanNotificationHelper.EXTRA_FOLLOW_UP_PARENT_SCAN_ID)
        if (!followUpParentId.isNullOrBlank()) {
            followUpScanIdExtra = followUpParentId
            return
        }
        val shouldOpenHistory = intent.getBooleanExtra(ScanNotificationHelper.EXTRA_OPEN_HISTORY, false)
        val scanId = intent.getStringExtra(ScanNotificationHelper.EXTRA_OPEN_SCAN_ID)
        if (shouldOpenHistory || !scanId.isNullOrBlank()) {
            openHistoryFlag = true
            openScanId = scanId
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HealthyCroppingRoot(
    auth: FirebaseAuth = Firebase.auth,
    pendingOpenHistory: Boolean = false,
    pendingOpenScanId: String? = null,
    pendingFollowUpScanId: String? = null,
    onConsumeNotificationOpen: () -> Unit = {},
    onConsumeFollowUpOpen: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageRepo = remember(context) { LanguageRepository(context.applicationContext) }
    val language by languageRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BANGLA)
    val themePreference by languageRepo.themePreferenceFlow.collectAsStateWithLifecycle(
        initialValue = AppThemePreference()
    )
    val strings = remember(language) { stringsFor(language) }
    var showThemePicker by remember { mutableStateOf(false) }

    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            kotlinx.coroutines.delay(250L)
            if (auth.currentUser == null) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {},
                    onUnauthenticated = {},
                    scope = scope
                )
            }
        }
    }

    val user = currentUser
    val isLoginScreen = user == null
    LaunchedEffect(isLoginScreen) {
        if (isLoginScreen) {
            showThemePicker = false
        }
    }
    val effectiveThemePref = resolveEffectiveThemePreference(
        saved = themePreference,
        isLoginScreen = isLoginScreen
    )

    HealthyCroppingTheme(themePreference = effectiveThemePref) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
        ) {
            if (user == null) {
                AuthScreen(
                    language = language,
                    strings = strings,
                    onLanguageChange = { newLang ->
                        scope.launch { languageRepo.setLanguage(newLang) }
                    },
                    onAuthSuccess = {}
                )
            } else {
                val uid = user.uid
                key(uid) {
                    AuthenticatedShell(
                        userId = uid,
                        userName = user.displayName,
                        language = language,
                        strings = strings,
                        languageRepo = languageRepo,
                        pendingOpenHistory = pendingOpenHistory,
                        pendingOpenScanId = pendingOpenScanId,
                        pendingFollowUpScanId = pendingFollowUpScanId,
                        onConsumeNotificationOpen = onConsumeNotificationOpen,
                        onConsumeFollowUpOpen = onConsumeFollowUpOpen,
                        onLanguageChange = { newLang ->
                            scope.launch { languageRepo.setLanguage(newLang) }
                        },
                        onOpenThemePicker = { showThemePicker = true },
                        onSignOut = {
                            signOutUser(credentialManager = credentialManager, scope = scope)
                        }
                    )
                }

                if (showThemePicker) {
                    ThemePickerDialog(
                        currentPreference = themePreference,
                        strings = strings,
                        onSelectPreference = { newPref ->
                            scope.launch { languageRepo.setThemePreference(newPref) }
                        },
                        onDismiss = { showThemePicker = false }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    userId: String,
    userName: String?,
    language: AppLanguage,
    strings: UiStrings,
    languageRepo: LanguageRepository,
    pendingOpenHistory: Boolean,
    pendingOpenScanId: String?,
    pendingFollowUpScanId: String?,
    onConsumeNotificationOpen: () -> Unit,
    onConsumeFollowUpOpen: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenThemePicker: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notificationHelper = remember(context) { ScanNotificationHelper(context.applicationContext) }
    val viewModel: MainViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val networkMonitor = NetworkMonitor(app)
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val roomDb = HealthyCroppingDatabase.getInstance(app)
                val scanNotifHelper = ScanNotificationHelper(app)
                val reminderRepo = ReminderRepository(
                    context = app,
                    db = db,
                    isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                    notificationHelper = scanNotifHelper
                )
                val planRepo = TreatmentPlanRepository(
                    context = app,
                    db = db,
                    isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                    reminderRepository = reminderRepo
                )
                MainViewModel(
                    repository = FarmAndScanRepository(
                        db = db,
                        isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                        scanCacheDao = roomDb.scanCacheDao(),
                        farmCacheDao = roomDb.farmCacheDao(),
                        appContext = app
                    ),
                    aiRepository = CropAiRepository(app),
                    networkMonitor = networkMonitor,
                    offlineAnalyzer = OfflineCropAnalyzer(app),
                    pendingQueue = PendingScanQueue(app),
                    currentUserId = userId,
                    nearbyLocator = NearbyLocatorService(
                        context = app,
                        nearbyAgroCacheDao = roomDb.nearbyAgroCacheDao()
                    ),
                    notificationHelper = scanNotifHelper,
                    reminderRepository = reminderRepo,
                    diseaseGuideDao = roomDb.diseaseGuideDao(),
                    appContext = app,
                    languageRepository = languageRepo,
                    treatmentPlanRepository = planRepo,
                    farmWeatherCacheDao = roomDb.farmWeatherCacheDao()
                )
            }
        }
    )

    LaunchedEffect(language) {
        viewModel.setLanguage(language)
        notificationHelper.ensureChannel(language)
    }

    var canScheduleExactAlarms by remember { mutableStateOf(viewModel.canScheduleExactAlarms()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, language) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canScheduleExactAlarms = viewModel.canScheduleExactAlarms()
                viewModel.refreshLocationPermissionFlag()
                viewModel.refreshNetworkAndSync(language)
                scope.launch(Dispatchers.IO) {
                    RemoteConfigRepository.shared().fetchAndActivateNonBlocking()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingScans by viewModel.pendingScans.collectAsStateWithLifecycle()
    val upcomingReminders by viewModel.upcomingReminders.collectAsStateWithLifecycle()
    val allReminders by viewModel.allReminders.collectAsStateWithLifecycle()
    val activeRemindersByScanId by viewModel.activeRemindersByScanId.collectAsStateWithLifecycle()
    val nearbyUiState by viewModel.nearbyUiState.collectAsStateWithLifecycle()
    val weatherUiState by viewModel.weatherUiState.collectAsStateWithLifecycle()
    val cachedNearbyAgro by viewModel.cachedNearbyAgro.collectAsStateWithLifecycle()
    val diseaseGuides by viewModel.diseaseGuides.collectAsStateWithLifecycle()
    val isSyncingPending by viewModel.isSyncingPending.collectAsStateWithLifecycle()
    val syncStatusMessage by viewModel.syncStatusMessage.collectAsStateWithLifecycle()
    val farmsState by viewModel.farmsState.collectAsStateWithLifecycle()
    val scansState by viewModel.scansState.collectAsStateWithLifecycle()
    val selectedCrop by viewModel.selectedCrop.collectAsStateWithLifecycle()
    val selectedVariety by viewModel.selectedVariety.collectAsStateWithLifecycle()
    val farmerNotes by viewModel.farmerNotes.collectAsStateWithLifecycle()
    val selectedFarmId by viewModel.selectedFarmId.collectAsStateWithLifecycle()
    val followUpParentScan by viewModel.followUpParentScan.collectAsStateWithLifecycle()
    val diagnosisState by viewModel.diagnosisState.collectAsStateWithLifecycle()
    val followUpState by viewModel.followUpState.collectAsStateWithLifecycle()
    val beforeAfterState by viewModel.beforeAfterState.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val historySelectedScan by viewModel.historySelectedScan.collectAsStateWithLifecycle()
    val isTranslatingResult by viewModel.isTranslatingResult.collectAsStateWithLifecycle()
    val dailyScanCount by viewModel.dailyScanCount.collectAsStateWithLifecycle()
    val remoteConfigSnapshot by RemoteConfigRepository.shared().snapshot.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val userDistrictUpazila by viewModel.userDistrictUpazila.collectAsStateWithLifecycle()
    val userPreferredCrops by viewModel.userPreferredCrops.collectAsStateWithLifecycle()
    val cameraRationaleShown by viewModel.cameraRationaleShown.collectAsStateWithLifecycle()
    val notificationRationaleShown by viewModel.notificationRationaleShown.collectAsStateWithLifecycle()
    val historyPageScans by viewModel.historyPageScans.collectAsStateWithLifecycle()
    val historyHasMore by viewModel.historyHasMore.collectAsStateWithLifecycle()
    val historyIsLoadingMore by viewModel.historyIsLoadingMore.collectAsStateWithLifecycle()
    val historySearchResults by viewModel.historySearchResults.collectAsStateWithLifecycle()
    val farmsStripScans by viewModel.farmsStripScans.collectAsStateWithLifecycle()
    val farmsStripHasMore by viewModel.farmsStripHasMore.collectAsStateWithLifecycle()
    val farmsStripIsLoadingMore by viewModel.farmsStripIsLoadingMore.collectAsStateWithLifecycle()
    val accountDeletionState by viewModel.accountDeletionState.collectAsStateWithLifecycle()
    val activePlans by viewModel.activePlans.collectAsStateWithLifecycle()
    val activePlansByScanId by viewModel.activePlansByScanId.collectAsStateWithLifecycle()
    val farmWeatherCacheByFarmId by viewModel.farmWeatherCacheByFarmId.collectAsStateWithLifecycle()
    val localUnitSettings by viewModel.localUnitSettings.collectAsStateWithLifecycle()
    val duplicateScanPrompt by viewModel.duplicateScanPrompt.collectAsStateWithLifecycle()
    val inAppUpdateCoordinator = remember(context) { InAppUpdateCoordinator(context.applicationContext) }
    val inAppUpdateSnapshot by inAppUpdateCoordinator.snapshot.collectAsStateWithLifecycle()
    val inAppUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { _ ->
        scope.launch(Dispatchers.IO) {
            inAppUpdateCoordinator.checkForUpdates()
        }
    }

    DisposableEffect(inAppUpdateCoordinator) {
        inAppUpdateCoordinator.startListening()
        onDispose { inAppUpdateCoordinator.stopListening() }
    }

    LaunchedEffect(userId) {
        withContext(Dispatchers.IO) {
            inAppUpdateCoordinator.checkForUpdates()
        }
    }

    LaunchedEffect(userId, remoteConfigSnapshot.weatherAlertsEnabled) {
        if (remoteConfigSnapshot.weatherAlertsEnabled) {
            WeatherAlertWorker.enqueueDaily(context)
        }
    }

    if (onboardingCompleted == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    if (onboardingCompleted == false) {
        OnboardingScreen(
            language = language,
            strings = strings,
            initialDistrict = userDistrictUpazila,
            initialCrops = userPreferredCrops,
            onLanguageChange = onLanguageChange,
            onComplete = { district, selectedCrops, optionalFarmName ->
                if (optionalFarmName.isNotBlank()) {
                    val firstCrop = selectedCrops.firstOrNull()?.let { CropType.fromWire(it) } ?: CropType.RICE
                    viewModel.saveFarm(
                        existingId = null,
                        name = optionalFarmName,
                        location = district,
                        primaryCrop = firstCrop,
                        plotCount = 1,
                        notes = "",
                        onComplete = {}
                    )
                }
                AnalyticsEvents.logOnboardingCompleted()
                viewModel.completeOnboarding(district, selectedCrops)
            },
            onSkip = {
                AnalyticsEvents.logOnboardingCompleted()
                viewModel.skipOnboarding()
            }
        )
        return
    }

    var showNotificationRationaleDialog by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.markNotificationRationaleShown()
    }

    fun maybePromptNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif && !notificationRationaleShown) {
                showNotificationRationaleDialog = true
            }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(currentRoute) {
        viewModel.setUserOnScanScreen(currentRoute == ROUTE_SCAN)
    }

    val allScans = (scansState as? com.example.ui.viewmodel.UiState.Success)?.data.orEmpty()
    val liveHistorySelectedScan = historySelectedScan?.let { selected ->
        val remote = allScans.firstOrNull { it.id.isNotBlank() && it.id == selected.id }
        if (remote == null) {
            selected
        } else {
            selected.copy(
                treatmentStartedAt = remote.treatmentStartedAt ?: selected.treatmentStartedAt,
                lastFollowUpScanId = remote.lastFollowUpScanId ?: selected.lastFollowUpScanId,
                recoveryProbability = remote.recoveryProbability ?: selected.recoveryProbability,
                feedbackHelpful = remote.feedbackHelpful ?: selected.feedbackHelpful,
                feedbackReason = remote.feedbackReason ?: selected.feedbackReason,
                feedbackAt = remote.feedbackAt ?: selected.feedbackAt,
                nearbyAgroPlaces = selected.nearbyAgroPlaces.ifEmpty { remote.nearbyAgroPlaces },
                locationLabel = selected.locationLabel ?: remote.locationLabel
            )
        }
    }
    val nearestOfficeWithPhone = remember(nearbyUiState.places) {
        nearbyUiState.places.firstOrNull { !it.phone.isNullOrBlank() }
    }
    var showReminderHub by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<CareReminder?>(null) }
    var showHomeReminderPicker by remember { mutableStateOf(false) }
    var homeReminderTargetScan by remember { mutableStateOf<ScanRecord?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showLocalUnitsDialog by remember { mutableStateOf(false) }
    var debugEvalReport by remember { mutableStateOf<ClassifierEvalReport?>(null) }
    var isRunningDebugEval by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val triggerInPlaceReauth: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { viewModel.onReauthSucceeded(language) },
            onAuthError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            scope = scope
        )
    }

    LaunchedEffect(actionError) {
        val err = actionError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearActionError()
        }
    }

    LaunchedEffect(syncStatusMessage) {
        val msg = syncStatusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncStatusMessage()
        }
    }

    val tabs = remember(strings) {
        buildAppNavTabs(strings)
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openNearbyScreen() {
        AnalyticsEvents.logNearbyOpened()
        viewModel.loadNearbyPlaces(language, forceRefresh = false)
        if (currentRoute != ROUTE_NEARBY) {
            navController.navigate(ROUTE_NEARBY) {
                launchSingleTop = true
            }
        }
    }

    fun openGuideEntry(guideId: String) {
        navController.navigate("$ROUTE_FARMS_GUIDE?guideEntryId=$guideId") {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
        }
    }

    LaunchedEffect(pendingOpenHistory, pendingOpenScanId, scansState) {
        if (pendingOpenHistory || !pendingOpenScanId.isNullOrBlank()) {
            navigateTab(ROUTE_HISTORY)
            val scansList = (scansState as? com.example.ui.viewmodel.UiState.Success)?.data
            if (scansList != null) {
                val matched = pendingOpenScanId?.let { targetId ->
                    scansList.firstOrNull { it.id == targetId }
                } ?: scansList.firstOrNull()
                if (matched != null) {
                    viewModel.selectHistoryScan(matched)
                }
                onConsumeNotificationOpen()
            }
        }
    }

    LaunchedEffect(pendingFollowUpScanId, scansState) {
        val targetFollowUpId = pendingFollowUpScanId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        viewModel.startFollowUpScanById(targetFollowUpId)
        navigateTab(ROUTE_SCAN)
        onConsumeFollowUpOpen()
    }

    val haptic = LocalHapticFeedback.current
    val privacyPolicyUrl = stringResource(R.string.privacy_policy_url)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isCompactTopBar = maxWidth < 430.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.Sprout,
                                        contentDescription = strings.appTitle,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            MainTopBarActions(
                                isOnline = isOnline,
                                pendingCount = pendingScans.size,
                                isSyncingPending = isSyncingPending,
                                upcomingReminderCount = upcomingReminders.size,
                                currentLanguage = language,
                                strings = strings,
                                compactStatus = isCompactTopBar,
                                onSyncClick = { viewModel.refreshNetworkAndSync(language) },
                                onSelectLanguage = onLanguageChange,
                                onOpenNearby = { openNearbyScreen() },
                                onOpenReminderHub = { showReminderHub = true },
                                onOpenThemePicker = onOpenThemePicker,
                                onOpenAccountDeletion = { viewModel.openAccountDeletionDialog() },
                                onOpenLocalUnits = { showLocalUnitsDialog = true },
                                onOpenPrivacyPolicy = {
                                    openExternalWebUrl(
                                        context = context,
                                        url = privacyPolicyUrl
                                    )
                                },
                                onOpenDebugClassifierEval = if (BuildConfig.DEBUG) {
                                    {
                                        if (!isRunningDebugEval) {
                                            isRunningDebugEval = true
                                            scope.launch {
                                                debugEvalReport = OfflineClassifierEvalHarness.runEvaluation(context)
                                                isRunningDebugEval = false
                                            }
                                        }
                                    }
                                } else null,
                                onSignOutClick = { showSignOutConfirm = true }
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            },
            bottomBar = {
                if (!useRail && currentRoute != ROUTE_NEARBY) {
                    AppBottomNavigationBar(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        haptic = haptic,
                        onSelectTab = { route -> navigateTab(route) },
                        onLongPressHistory = { showReminderHub = true }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                ConnectivityStatusStrip(
                    isOnline = isOnline,
                    pendingCount = pendingScans.size,
                    isSyncing = isSyncingPending,
                    strings = strings,
                    onSyncNow = { viewModel.refreshNetworkAndSync(language) }
                )
                InAppUpdateBanner(
                    snapshot = inAppUpdateSnapshot,
                    strings = strings,
                    onUpdateNow = { inAppUpdateCoordinator.startUpdateFlow(inAppUpdateLauncher) },
                    onRestartToApply = {
                        scope.launch { inAppUpdateCoordinator.completeDownloadedUpdate() }
                    },
                    onDismiss = { inAppUpdateCoordinator.dismissPrompt() }
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (useRail) {
                        AppNavigationRail(
                            tabs = tabs,
                            currentRoute = currentRoute,
                            haptic = haptic,
                            onSelectTab = { route -> navigateTab(route) },
                            onLongPressHistory = { showReminderHub = true }
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        enterTransition = {
                            if (reduceMotion) EnterTransition.None else fadeIn(animationSpec = tween(220))
                        },
                        exitTransition = {
                            if (reduceMotion) ExitTransition.None else fadeOut(animationSpec = tween(180))
                        },
                        popEnterTransition = {
                            if (reduceMotion) EnterTransition.None else fadeIn(animationSpec = tween(220))
                        },
                        popExitTransition = {
                            if (reduceMotion) ExitTransition.None else fadeOut(animationSpec = tween(180))
                        }
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                userName = userName,
                                strings = strings,
                                language = language,
                                farmsState = farmsState,
                                scansState = scansState,
                                isOnline = isOnline,
                                pendingCount = pendingScans.size,
                                isSyncingPending = isSyncingPending,
                                onSyncPending = { viewModel.syncPendingNow(language) },
                                onStartScan = { crop: CropType ->
                                    viewModel.clearFollowUpParent()
                                    viewModel.selectCrop(crop)
                                    navigateTab(ROUTE_SCAN)
                                },
                                onOpenHistory = { navigateTab(ROUTE_HISTORY) },
                                onSelectScan = { scan ->
                                    viewModel.selectHistoryScan(scan)
                                    navigateTab(ROUTE_HISTORY)
                                },
                                upcomingReminders = upcomingReminders,
                                activeRemindersByScanId = activeRemindersByScanId,
                                canScheduleExactAlarms = canScheduleExactAlarms,
                                onMarkReminderDone = { id -> viewModel.markReminderDone(id, language) },
                                onSnoozeReminder = { id -> viewModel.snoozeReminder(id, language) },
                                onDeleteReminder = { id -> viewModel.deleteReminder(id, language) },
                                onOpenReminderScan = { targetScanId ->
                                    val matched = allScans.firstOrNull { it.id == targetScanId }
                                    if (matched != null) {
                                        viewModel.selectHistoryScan(matched)
                                        navigateTab(ROUTE_HISTORY)
                                    }
                                },
                                onRequestExactAlarmPermission = {
                                    viewModel.buildExactAlarmSettingsIntent()?.let { settingsIntent ->
                                        runCatching { context.startActivity(settingsIntent) }
                                    }
                                },
                                onAddReminderClick = { showHomeReminderPicker = true },
                                onOpenReminderHub = { showReminderHub = true },
                                onOpenFarms = { navigateTab(ROUTE_FARMS_GUIDE) },
                                onRetry = { viewModel.retryLoadData() },
                                weatherAlertsEnabled = remoteConfigSnapshot.weatherAlertsEnabled,
                                weatherReport = weatherUiState.report,
                                isWeatherLoading = weatherUiState.isLoading,
                                weatherError = weatherUiState.errorMessage,
                                onRefreshWeather = { viewModel.refreshWeather(language, forceRefresh = true) },
                                activePlans = activePlans,
                                onOpenPlanScan = { scanId ->
                                    val matched = allScans.firstOrNull { it.id == scanId }
                                    if (matched != null) {
                                        viewModel.selectHistoryScan(matched)
                                        navigateTab(ROUTE_HISTORY)
                                    }
                                },
                                newUiEnabled = remoteConfigSnapshot.newUiEnabled
                            )
                        }
                        composable(ROUTE_SCAN) {
                            val activeScanId = (diagnosisState as? DiagnosisUiState.Success)?.scan?.id.orEmpty()
                            val checkedSteps by remember(activeScanId) {
                                if (activeScanId.isNotBlank()) {
                                    viewModel.observeCheckedActionSteps(activeScanId)
                                } else {
                                    flowOf(emptySet())
                                }
                            }.collectAsStateWithLifecycle(initialValue = emptySet())

                            ScanScreen(
                                strings = strings,
                                language = language,
                                isOnline = isOnline,
                                selectedCrop = selectedCrop,
                                selectedVariety = selectedVariety,
                                farmerNotes = farmerNotes,
                                selectedFarmId = selectedFarmId,
                                farmsState = farmsState,
                                diagnosisState = diagnosisState,
                                followUpState = followUpState,
                                onSelectCrop = viewModel::selectCrop,
                                onUpdateVariety = viewModel::updateSelectedVariety,
                                onUpdateFarmerNotes = viewModel::updateFarmerNotes,
                                onSelectFarm = viewModel::selectFarm,
                                onAnalyzePhoto = { bmp, crop, variety, notes, farm ->
                                    viewModel.analyzeCropPhoto(bmp, crop, variety, notes, farm, language)
                                },
                                onRefineOfflineSymptom = viewModel::refineOfflineSymptom,
                                onAskFollowUp = { scan, q ->
                                    viewModel.askFollowUp(scan, q, language)
                                },
                                onResetScan = viewModel::resetDiagnosis,
                                followUpParentScan = followUpParentScan,
                                allScans = allScans,
                                cachedNearbyAgro = cachedNearbyAgro,
                                isTranslating = isTranslatingResult,
                                onClearFollowUpParent = viewModel::clearFollowUpParent,
                                onMarkTreatmentStarted = { scan ->
                                    viewModel.markTreatmentStarted(scan, language)
                                },
                                onScheduleReminder = { scan, triggerAtMs, repeatRule, customDays, note ->
                                    viewModel.scheduleCareReminder(
                                        scan = scan,
                                        triggerAtEpochMs = triggerAtMs,
                                        repeatRule = repeatRule,
                                        customIntervalDays = customDays,
                                        note = note,
                                        language = language
                                    )
                                    maybePromptNotificationPermission()
                                },
                                onAnswerOfflineQuestion = viewModel::updateOfflineSymptomAnswers,
                                onApplyOfflineSuggestedCrop = viewModel::applyOfflineSuggestedCrop,
                                onScheduleOfflineReminder = { cropType, report, farmName, pendingItemId, triggerAtMs, repeatRule, customDays, note ->
                                    viewModel.scheduleCareReminderFromOffline(
                                        cropType = cropType,
                                        report = report,
                                        farmName = farmName,
                                        pendingItemId = pendingItemId,
                                        triggerAtEpochMs = triggerAtMs,
                                        repeatRule = repeatRule,
                                        customIntervalDays = customDays,
                                        note = note,
                                        language = language
                                    )
                                    maybePromptNotificationPermission()
                                },
                                activeRemindersByScanId = activeRemindersByScanId,
                                allReminders = allReminders,
                                onUpdateReminder = { reminderId, triggerAtMs, repeatRule, customDays, note ->
                                    viewModel.updateCareReminder(
                                        reminderId = reminderId,
                                        triggerAtEpochMs = triggerAtMs,
                                        repeatRule = repeatRule,
                                        customIntervalDays = customDays,
                                        note = note,
                                        language = language
                                    )
                                    maybePromptNotificationPermission()
                                },
                                onOpenNearby = { openNearbyScreen() },
                                onReauthenticateClick = triggerInPlaceReauth,
                                onSubmitFeedback = { scan, helpful, reason ->
                                    viewModel.submitScanFeedback(scan, helpful, reason, language)
                                },
                                blurMin = remoteConfigSnapshot.blurMin,
                                dailyScanCount = dailyScanCount,
                                dailyScanSoftCap = remoteConfigSnapshot.dailyScanSoftCap,
                                cameraRationaleShown = cameraRationaleShown,
                                onMarkCameraRationaleShown = viewModel::markCameraRationaleShown,
                                checkedActionStepsForScan = { targetId ->
                                    if (targetId == activeScanId) checkedSteps else emptySet()
                                },
                                onToggleActionStepDone = { scan, stepIdx ->
                                    viewModel.toggleActionStepDone(scan.id, stepIdx)
                                },
                                onLoadFullPhoto = { scan -> viewModel.loadFullScanPhotoBitmap(scan) },
                                activePlansByScanId = activePlansByScanId,
                                localUnitSettings = localUnitSettings,
                                nearestOfficeWithPhone = nearestOfficeWithPhone,
                                onStartTreatmentPlan = { scan ->
                                    viewModel.startTreatmentPlan(scan, language)
                                    maybePromptNotificationPermission()
                                },
                                onTogglePlanStep = { planId, stepId ->
                                    viewModel.togglePlanStep(planId, stepId)
                                },
                                onUpdatePlanCheckpoints = { planId, days, scan ->
                                    viewModel.updatePlanCheckpoints(planId, days, scan, language)
                                    maybePromptNotificationPermission()
                                },
                                onTakeFollowUpPhoto = { scan ->
                                    viewModel.startFollowUpScan(scan)
                                    navigateTab(ROUTE_SCAN)
                                },
                                onOpenInGuide = { guideId -> openGuideEntry(guideId) },
                                onSubmitStructuredFeedback = { scan, verdict, cropId, diseaseId, consent, reason ->
                                    viewModel.submitStructuredFeedback(
                                        scan = scan,
                                        verdict = verdict,
                                        correctCropId = cropId,
                                        correctDiseaseId = diseaseId,
                                        photoConsent = consent,
                                        reason = reason,
                                        language = language
                                    )
                                },
                                duplicateScanPrompt = duplicateScanPrompt,
                                onViewDuplicateScan = { prompt ->
                                    viewModel.viewDuplicateScanResult(prompt, language)
                                },
                                onScanAnywayDuplicate = { prompt ->
                                    viewModel.analyzeCropPhoto(
                                        bitmap = prompt.bitmap,
                                        cropType = prompt.cropType,
                                        cropVariety = prompt.cropVariety,
                                        farmerNotes = prompt.farmerNotes,
                                        selectedFarm = prompt.selectedFarm,
                                        language = language,
                                        bypassDuplicateCheck = true
                                    )
                                },
                                onDismissDuplicatePrompt = viewModel::dismissDuplicateScanPrompt
                            )
                        }
                        composable(ROUTE_HISTORY) {
                            LaunchedEffect(Unit) {
                                viewModel.loadHistoryInitial()
                            }
                            val historyScanId = liveHistorySelectedScan?.id.orEmpty()
                            val historyCheckedSteps by remember(historyScanId) {
                                if (historyScanId.isNotBlank()) {
                                    viewModel.observeCheckedActionSteps(historyScanId)
                                } else {
                                    flowOf(emptySet())
                                }
                            }.collectAsStateWithLifecycle(initialValue = emptySet())

                            HistoryScreen(
                                strings = strings,
                                language = language,
                                isOnline = isOnline,
                                scansState = scansState,
                                selectedScan = liveHistorySelectedScan,
                                followUpState = followUpState,
                                cachedNearbyAgro = cachedNearbyAgro,
                                isTranslating = isTranslatingResult,
                                onSelectScan = { scan ->
                                    viewModel.selectHistoryScan(scan)
                                },
                                onDeleteScan = { id -> viewModel.deleteScan(id) },
                                onAskFollowUp = { scan, q ->
                                    viewModel.askFollowUp(scan, q, language)
                                },
                                onStartScan = {
                                    viewModel.clearFollowUpParent()
                                    navigateTab(ROUTE_SCAN)
                                },
                                onMarkTreatmentStarted = { scan ->
                                    viewModel.markTreatmentStarted(scan, language)
                                },
                                onScheduleReminder = { scan, triggerAtMs, repeatRule, customDays, note ->
                                    viewModel.scheduleCareReminder(
                                        scan = scan,
                                        triggerAtEpochMs = triggerAtMs,
                                        repeatRule = repeatRule,
                                        customIntervalDays = customDays,
                                        note = note,
                                        language = language
                                    )
                                    maybePromptNotificationPermission()
                                },
                                activeRemindersByScanId = activeRemindersByScanId,
                                allReminders = allReminders,
                                onUpdateReminder = { reminderId, triggerAtMs, repeatRule, customDays, note ->
                                    viewModel.updateCareReminder(
                                        reminderId = reminderId,
                                        triggerAtEpochMs = triggerAtMs,
                                        repeatRule = repeatRule,
                                        customIntervalDays = customDays,
                                        note = note,
                                        language = language
                                    )
                                    maybePromptNotificationPermission()
                                },
                                onOpenReminderHub = { showReminderHub = true },
                                onOpenNearby = { openNearbyScreen() },
                                onReauthenticateClick = triggerInPlaceReauth,
                                onSubmitFeedback = { scan, helpful, reason ->
                                    viewModel.submitScanFeedback(scan, helpful, reason, language)
                                },
                                onRetry = { viewModel.retryLoadData() },
                                checkedActionStepsForScan = { targetId ->
                                    if (targetId == historyScanId) historyCheckedSteps else emptySet()
                                },
                                onToggleActionStepDone = { scan, stepIdx ->
                                    viewModel.toggleActionStepDone(scan.id, stepIdx)
                                },
                                paginatedScans = historyPageScans,
                                hasMoreScans = historyHasMore,
                                isLoadingMoreScans = historyIsLoadingMore,
                                searchResults = historySearchResults,
                                onLoadMoreScans = { viewModel.loadHistoryNextPage() },
                                onFilterChange = { status -> viewModel.setHistoryFilter(status) },
                                onSearchQueryChange = { q -> viewModel.setHistorySearchQuery(q) },
                                onLoadFullPhoto = { scan -> viewModel.loadFullScanPhotoBitmap(scan) },
                                activePlansByScanId = activePlansByScanId,
                                localUnitSettings = localUnitSettings,
                                nearestOfficeWithPhone = nearestOfficeWithPhone,
                                onStartTreatmentPlan = { scan ->
                                    viewModel.startTreatmentPlan(scan, language)
                                    maybePromptNotificationPermission()
                                },
                                onTogglePlanStep = { planId, stepId ->
                                    viewModel.togglePlanStep(planId, stepId)
                                },
                                onUpdatePlanCheckpoints = { planId, days, scan ->
                                    viewModel.updatePlanCheckpoints(planId, days, scan, language)
                                    maybePromptNotificationPermission()
                                },
                                onTakeFollowUpPhoto = { scan ->
                                    viewModel.startFollowUpScan(scan)
                                    navigateTab(ROUTE_SCAN)
                                },
                                onOpenInGuide = { guideId -> openGuideEntry(guideId) },
                                onSubmitStructuredFeedback = { scan, verdict, cropId, diseaseId, consent, reason ->
                                    viewModel.submitStructuredFeedback(
                                        scan = scan,
                                        verdict = verdict,
                                        correctCropId = cropId,
                                        correctDiseaseId = diseaseId,
                                        photoConsent = consent,
                                        reason = reason,
                                        language = language
                                    )
                                }
                            )
                        }
                        composable(
                            route = ROUTE_FARMS_GUIDE_PATTERN,
                            arguments = listOf(
                                navArgument("scanId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                                navArgument("guideEntryId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { backStack ->
                            LaunchedEffect(Unit) {
                                viewModel.loadFarmsStripInitial()
                            }
                            val preselectedScanId = backStack.arguments?.getString("scanId")
                            val guideEntryId = backStack.arguments?.getString("guideEntryId")
                            FarmsAndGuideScreen(
                                strings = strings,
                                language = language,
                                isOnline = isOnline,
                                farmsState = farmsState,
                                onSaveFarm = viewModel::saveFarm,
                                onDeleteFarm = viewModel::deleteFarm,
                                diseaseGuides = diseaseGuides,
                                cachedNearbyAgro = cachedNearbyAgro,
                                onScanCrop = { crop ->
                                    viewModel.clearFollowUpParent()
                                    viewModel.selectCrop(crop)
                                    navigateTab(ROUTE_SCAN)
                                },
                                onOpenNearby = { openNearbyScreen() },
                                scansState = scansState,
                                beforeAfterState = beforeAfterState,
                                preselectedScanId = preselectedScanId,
                                onSyncBeforeAfter = viewModel::syncBeforeAfterForScan,
                                onSelectAfterPhotoUri = { scan, uri ->
                                    viewModel.uploadActualAfterPhotoFromUri(context, uri, scan, language)
                                },
                                onRemoveAfterPhoto = viewModel::removeActualAfterPhoto,
                                onTakeFollowUpScan = { parentScan ->
                                    viewModel.startFollowUpScan(parentScan)
                                    navigateTab(ROUTE_SCAN)
                                },
                                onOpenFollowUpScan = { followUp ->
                                    viewModel.selectHistoryScan(followUp)
                                    navigateTab(ROUTE_HISTORY)
                                },
                                onStartNewScan = {
                                    viewModel.clearFollowUpParent()
                                    navigateTab(ROUTE_SCAN)
                                },
                                onReauthenticateClick = triggerInPlaceReauth,
                                allReminders = allReminders,
                                onRetry = { viewModel.retryLoadData() },
                                comparisonScans = farmsStripScans,
                                hasMoreComparisonScans = farmsStripHasMore,
                                isLoadingMoreComparisonScans = farmsStripIsLoadingMore,
                                onLoadMoreComparisonScans = { viewModel.loadMoreFarmsStripScans() },
                                onLoadFullPhoto = { scan -> viewModel.loadFullScanPhotoBitmap(scan) },
                                initialGuideEntryId = guideEntryId,
                                activePlans = activePlans,
                                localUnitSettings = localUnitSettings,
                                farmWeatherCache = farmWeatherCacheByFarmId,
                                onToggleFarmWeatherMute = { farm, muted ->
                                    viewModel.toggleFarmWeatherMute(farm, muted, language)
                                },
                                onSaveFarmDetails = { existingId, name, location, primaryCrop, plotCount, notes, growthStage, areaValue, areaUnit, plantingDateEpochMs, expectedHarvestDateEpochMs, onComplete ->
                                    viewModel.saveFarm(
                                        existingId = existingId,
                                        name = name,
                                        location = location,
                                        primaryCrop = primaryCrop,
                                        plotCount = plotCount,
                                        notes = notes,
                                        growthStage = growthStage,
                                        areaValue = areaValue,
                                        areaUnit = areaUnit,
                                        plantingDateEpochMs = plantingDateEpochMs,
                                        expectedHarvestDateEpochMs = expectedHarvestDateEpochMs,
                                        onComplete = onComplete
                                    )
                                }
                            )
                        }
                        composable(ROUTE_NEARBY) {
                            NearbyScreen(
                                uiState = nearbyUiState,
                                strings = strings,
                                language = language,
                                onRefresh = { viewModel.refreshNearbyPlaces(language) },
                                onSelectTypeFilter = viewModel::setNearbyTypeFilter,
                                onSelectRadiusKm = { km -> viewModel.setNearbyRadiusKm(km, language) },
                                onSelectPlace = viewModel::selectNearbyPlace,
                                onPermissionResult = {
                                    viewModel.refreshLocationPermissionFlag()
                                    viewModel.loadNearbyPlaces(language, forceRefresh = true)
                                },
                                onClose = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showReminderHub) {
        ReminderHubSheet(
            allReminders = allReminders,
            strings = strings,
            language = language,
            onDismiss = { showReminderHub = false },
            onAddReminder = {
                showReminderHub = false
                showHomeReminderPicker = true
            },
            onEditReminder = { reminder ->
                showReminderHub = false
                editingReminder = reminder
            },
            onMarkDone = { id -> viewModel.markReminderDone(id, language) },
            onDeleteReminder = { id -> viewModel.deleteReminder(id, language) },
            onOpenScan = { targetScanId ->
                val matched = allScans.firstOrNull { it.id == targetScanId }
                if (matched != null) {
                    showReminderHub = false
                    viewModel.selectHistoryScan(matched)
                    navigateTab(ROUTE_HISTORY)
                }
            }
        )
    }

    val remToEdit = editingReminder
    if (remToEdit != null) {
        val matchedScan = remember(remToEdit.id, allScans) {
            allScans.firstOrNull { it.id == remToEdit.scanId } ?: ScanRecord(
                id = remToEdit.scanId,
                cropDisplayName = remToEdit.cropDisplayName,
                diseaseName = remToEdit.diseaseName,
                languageCode = language.code
            )
        }
        SetCareReminderDialog(
            scan = matchedScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            existingReminder = remToEdit,
            previousReminders = allReminders,
            onDismiss = { editingReminder = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                viewModel.updateCareReminder(
                    reminderId = remToEdit.id,
                    triggerAtEpochMs = triggerAtMs,
                    repeatRule = repeatRule,
                    customIntervalDays = customDays,
                    note = note,
                    language = language
                )
                editingReminder = null
            }
        )
    }

    if (showHomeReminderPicker) {
        QuickReminderScanPickerDialog(
            scans = allScans,
            strings = strings,
            language = language,
            onDismiss = { showHomeReminderPicker = false },
            onSelectScan = { chosen ->
                showHomeReminderPicker = false
                homeReminderTargetScan = chosen
            }
        )
    }

    val homeReminderScan = homeReminderTargetScan
    if (homeReminderScan != null) {
        val existingForChosen = activeRemindersByScanId[homeReminderScan.id]
        SetCareReminderDialog(
            scan = homeReminderScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            existingReminder = existingForChosen,
            previousReminders = allReminders,
            onDismiss = { homeReminderTargetScan = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                if (existingForChosen != null) {
                    viewModel.updateCareReminder(
                        reminderId = existingForChosen.id,
                        triggerAtEpochMs = triggerAtMs,
                        repeatRule = repeatRule,
                        customIntervalDays = customDays,
                        note = note,
                        language = language
                    )
                } else {
                    viewModel.scheduleCareReminder(
                        scan = homeReminderScan,
                        triggerAtEpochMs = triggerAtMs,
                        repeatRule = repeatRule,
                        customIntervalDays = customDays,
                        note = note,
                        language = language
                    )
                }
                homeReminderTargetScan = null
                maybePromptNotificationPermission()
            }
        )
    }

    if (showNotificationRationaleDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationRationaleDialog = false
                viewModel.markNotificationRationaleShown()
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("notification_rationale_dialog"),
            icon = {
                Icon(
                    imageVector = AppIcons.Bell,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.permNotifTitle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = strings.permNotifDesc,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotificationRationaleDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            runCatching {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            viewModel.markNotificationRationaleShown()
                        }
                    },
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("notification_rationale_confirm_button")
                ) {
                    Text(strings.permAllowBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationRationaleDialog = false
                        viewModel.markNotificationRationaleShown()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("notification_rationale_dismiss_button")
                ) {
                    Text(strings.permNotNowBtn)
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = strings.signOutConfirmTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = strings.signOutConfirmBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    }
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
    if (accountDeletionState !is AccountDeletionUiState.Idle) {
        AccountDeletionDialog(
            state = accountDeletionState,
            isOnline = isOnline,
            strings = strings,
            onConfirmDelete = {
                viewModel.deleteAccountAndData(
                    context = context,
                    credentialManager = credentialManager,
                    language = language
                )
            },
            onDismiss = { viewModel.dismissAccountDeletionDialog() }
        )
    }
    if (showLocalUnitsDialog) {
        LocalUnitsSettingsDialog(
            currentSettings = localUnitSettings,
            strings = strings,
            language = language,
            onSave = { updated -> viewModel.updateLocalUnitSettings(updated) },
            onDismiss = { showLocalUnitsDialog = false }
        )
    }
    if (BuildConfig.DEBUG && debugEvalReport != null) {
        val report = debugEvalReport!!
        AlertDialog(
            onDismissRequest = { debugEvalReport = null },
            title = { Text("Offline Classifier Eval (Debug)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Engine: ${if (report.usedLiteRtModel) "LiteRT CompiledModel" else "HSV Heuristic Fallback"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Samples: ${report.totalSamples} | Top-1: ${(report.overallTop1Accuracy * 100).toInt()}% | Top-3: ${(report.overallTop3Accuracy * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    report.perClass.forEach { cls ->
                        Text(
                            text = "${cls.labelId}: Top-1 ${(cls.top1Accuracy * 100).toInt()}%, Top-3 ${(cls.top3Accuracy * 100).toInt()}% (n=${cls.total})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { debugEvalReport = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
internal fun MainTopBarActions(
    isOnline: Boolean,
    pendingCount: Int,
    isSyncingPending: Boolean,
    upcomingReminderCount: Int,
    currentLanguage: AppLanguage,
    strings: UiStrings,
    compactStatus: Boolean,
    onSyncClick: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenNearby: () -> Unit,
    onOpenReminderHub: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenAccountDeletion: () -> Unit = {},
    onOpenLocalUnits: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenDebugClassifierEval: (() -> Unit)? = null
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        NetworkStatusPill(
            isOnline = isOnline,
            pendingCount = pendingCount,
            isSyncing = isSyncingPending,
            strings = strings,
            compact = compactStatus,
            onClick = onSyncClick
        )
        Spacer(modifier = Modifier.width(4.dp))
        LanguageTogglePill(
            currentLanguage = currentLanguage,
            strings = strings,
            onSelectLanguage = onSelectLanguage
        )
        Box {
            IconButton(
                onClick = { showOverflowMenu = true },
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("top_bar_more_button")
            ) {
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.MoreVert,
                        contentDescription = strings.topBarMoreOptionsDesc,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    if (upcomingReminderCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .testTag("top_bar_more_badge")
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { showOverflowMenu = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuNearbyShops,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.MapPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenNearby()
                    },
                    modifier = Modifier.testTag("menu_item_nearby")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuReminders,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Bell,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = if (upcomingReminderCount > 0) {
                        {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("menu_reminders_badge")
                            ) {
                                Text(
                                    text = if (upcomingReminderCount > 99) "99+" else "$upcomingReminderCount",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    } else null,
                    onClick = {
                        showOverflowMenu = false
                        onOpenReminderHub()
                    },
                    modifier = Modifier.testTag("menu_item_reminders")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuThemeAndColors,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenThemePicker()
                    },
                    modifier = Modifier.testTag("menu_item_theme")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuLocalUnits,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Flask,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenLocalUnits()
                    },
                    modifier = Modifier.testTag("menu_item_local_units")
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuPrivacyPolicy,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenPrivacyPolicy()
                    },
                    modifier = Modifier.testTag("menu_item_privacy_policy")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.menuAccountAndData,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.ShieldCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenAccountDeletion()
                    },
                    modifier = Modifier.testTag("menu_item_account_data")
                )
                if (BuildConfig.DEBUG && onOpenDebugClassifierEval != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "ML Eval Harness (Debug)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.Flask,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            showOverflowMenu = false
                            onOpenDebugClassifierEval()
                        },
                        modifier = Modifier.testTag("menu_item_debug_ml_eval")
                    )
                }
            }
        }
        IconButton(
            onClick = onSignOutClick,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(
                imageVector = AppIcons.LogOut,
                contentDescription = strings.signOut,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun AccountDeletionDialog(
    state: AccountDeletionUiState,
    isOnline: Boolean,
    strings: UiStrings,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accountDeletionUrl = stringResource(R.string.account_deletion_url)
    var acknowledged by remember(state) { mutableStateOf(false) }
    val isInProgress = state is AccountDeletionUiState.InProgress

    AlertDialog(
        onDismissRequest = { if (!isInProgress) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("account_delete_dialog"),
        icon = {
            Icon(
                imageVector = AppIcons.Trash,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = strings.accountDeleteDialogTitle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.accountDeleteDialogSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = strings.accountDeleteDataList,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(
                    text = strings.accountDeleteKeepLanguageNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (!isOnline && !isInProgress) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_delete_offline_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.accountDeleteOfflineError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (state is AccountDeletionUiState.Error) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_delete_error_banner")
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (state is AccountDeletionUiState.InProgress) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("account_delete_progress")
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.4.dp,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = state.stepMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Checkbox) { acknowledged = !acknowledged }
                            .padding(vertical = 4.dp)
                            .testTag("account_delete_checkbox")
                    ) {
                        Checkbox(
                            checked = acknowledged,
                            onCheckedChange = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.accountDeleteCheckboxLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (state !is AccountDeletionUiState.InProgress) {
                    TextButton(
                        onClick = {
                            openExternalWebUrl(
                                context = context,
                                url = accountDeletionUrl
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("account_delete_web_link_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.accountDeleteWebLinkBtn)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = acknowledged && isOnline && !isInProgress,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("account_delete_confirm_button")
            ) {
                Text(strings.accountDeleteConfirmBtn)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isInProgress,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("account_delete_cancel_button")
            ) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
internal fun InAppUpdateBanner(
    snapshot: AppUpdateSnapshot,
    strings: UiStrings,
    onUpdateNow: () -> Unit,
    onRestartToApply: () -> Unit,
    onDismiss: () -> Unit
) {
    if (snapshot.action == AppUpdatePromptAction.NONE) return
    val isReadyToInstall = snapshot.action == AppUpdatePromptAction.COMPLETE_READY
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("in_app_update_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AppIcons.Sparkles,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (isReadyToInstall) strings.inAppUpdateReadyTitle else strings.inAppUpdateAvailableTitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = if (isReadyToInstall) onRestartToApply else onUpdateNow,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("in_app_update_action_button")
            ) {
                Text(
                    text = if (isReadyToInstall) strings.inAppUpdateRestartBtn else strings.inAppUpdateActionBtn,
                    fontWeight = FontWeight.Bold
                )
            }
            if (snapshot.action != AppUpdatePromptAction.IMMEDIATE_RECOMMENDED) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("in_app_update_dismiss_button")
                ) {
                    Text(strings.inAppUpdateDismissBtn)
                }
            }
        }
    }
}

internal fun openExternalWebUrl(context: Context, url: String): Boolean {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://")) return false
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

