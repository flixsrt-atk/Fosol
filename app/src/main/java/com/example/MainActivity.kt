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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.core.content.ContextCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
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
import com.example.data.firebase.ScanDiagnosticsTracker
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.warmUpAppCheck
import com.example.data.legal.ConsentGateDecision
import com.example.data.legal.ConsentState
import com.example.data.legal.ConsentStateMachine
import com.example.data.legal.ConsentTelemetryController
import com.example.data.legal.ConsentVersions
import com.example.data.legal.LegalDocType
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
import com.example.debug.PlaceholderUiAudit
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.ConsentGateScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.findHostActivity
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.components.AppBottomNavigationBar
import com.example.ui.components.AppNavigationDrawerSheet
import com.example.ui.components.AppNavigationRail
import com.example.ui.components.ConnectivityStatusStrip
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.components.LocalUnitsSettingsDialog
import com.example.ui.components.NAV_ROUTE_FARMS_GUIDE
import com.example.ui.components.NAV_ROUTE_FARMS_GUIDE_PATTERN
import com.example.ui.components.NAV_ROUTE_FEED
import com.example.ui.components.NAV_ROUTE_HISTORY
import com.example.ui.components.NAV_ROUTE_HOME
import com.example.ui.components.NAV_ROUTE_NEARBY
import com.example.ui.components.NAV_ROUTE_SCAN
import com.example.ui.components.QuickReminderScanPickerDialog
import com.example.ui.components.ReminderHubSheet
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.TermsAndPrivacyDialog
import com.example.ui.components.ThemeAndColourScreen
import com.example.ui.components.buildAppNavTabs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AgriFeedScreen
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
import com.example.ui.theme.warmUpAppFonts
import com.example.ui.viewmodel.AccountDeletionUiState
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ROUTE_HOME = NAV_ROUTE_HOME
private const val ROUTE_SCAN = NAV_ROUTE_SCAN
private const val ROUTE_HISTORY = NAV_ROUTE_HISTORY
private const val ROUTE_FARMS_GUIDE = NAV_ROUTE_FARMS_GUIDE
private const val ROUTE_FARMS_GUIDE_PATTERN = NAV_ROUTE_FARMS_GUIDE_PATTERN
private const val ROUTE_NEARBY = NAV_ROUTE_NEARBY
private const val ROUTE_FEED = NAV_ROUTE_FEED
private const val ROUTE_THEME = "theme_and_colour"
private const val ROUTE_ABOUT = "about"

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
    private var openFeedFlag by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) {
            lifecycleScope.launch(Dispatchers.IO) {
                PlaceholderUiAudit.assertNoPlaceholdersInDebug(applicationContext)
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            warmUpAppFonts(applicationContext)
        }

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        consumeNotificationExtras(intent)

        setContent {
            HealthyCroppingRoot(
                pendingOpenHistory = openHistoryFlag,
                pendingOpenScanId = openScanId,
                pendingFollowUpScanId = followUpScanIdExtra,
                pendingOpenFeed = openFeedFlag,
                onConsumeNotificationOpen = {
                    openHistoryFlag = false
                    openScanId = null
                },
                onConsumeFollowUpOpen = {
                    followUpScanIdExtra = null
                },
                onConsumeFeedOpen = {
                    openFeedFlag = false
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
        if (intent.getBooleanExtra(ScanNotificationHelper.EXTRA_OPEN_FEED, false)) {
            openFeedFlag = true
            return
        }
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
    authProvider: () -> FirebaseAuth = { Firebase.auth },
    requiredTermsVersion: Int = ConsentVersions.CURRENT_TERMS_VERSION,
    consentFlowOverride: Flow<ConsentState>? = null,
    onPostConsentBootstrap: suspend (Context) -> Unit = { appCtx ->
        withContext(Dispatchers.IO) {
            warmUpAppCheck(appCtx)
            val remoteConfig = RemoteConfigRepository.shared()
            remoteConfig.fetchAndActivateNonBlocking()
            remoteConfig.startRealtimeUpdates()
        }
    },
    pendingOpenHistory: Boolean = false,
    pendingOpenScanId: String? = null,
    pendingFollowUpScanId: String? = null,
    pendingOpenFeed: Boolean = false,
    onConsumeNotificationOpen: () -> Unit = {},
    onConsumeFollowUpOpen: () -> Unit = {},
    onConsumeFeedOpen: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageRepo = remember(context) { LanguageRepository(context.applicationContext) }
    val language by languageRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BANGLA)
    val themePreference by languageRepo.themePreferenceFlow.collectAsStateWithLifecycle(
        initialValue = AppThemePreference()
    )
    val consentState by (consentFlowOverride ?: languageRepo.consentStateFlow)
        .collectAsStateWithLifecycle(initialValue = null)
    val consentDecision = ConsentStateMachine.evaluate(
        loadedState = consentState,
        requiredVersion = requiredTermsVersion
    )
    val strings = remember(language) { stringsFor(language) }
    var showThemePicker by remember { mutableStateOf(false) }

    LaunchedEffect(consentDecision) {
        when (consentDecision) {
            is ConsentGateDecision.Accepted -> {
                ConsentTelemetryController.sync(
                    context = context.applicationContext,
                    state = consentDecision.state,
                    requiredVersion = requiredTermsVersion
                )
            }
            is ConsentGateDecision.RequireConsent -> {
                showThemePicker = false
                ConsentTelemetryController.sync(
                    context = context.applicationContext,
                    state = consentDecision.previousState,
                    requiredVersion = requiredTermsVersion
                )
            }
            ConsentGateDecision.Loading -> Unit
        }
    }

    val effectiveThemePref = resolveEffectiveThemePreference(
        saved = themePreference,
        isLoginScreen = consentDecision !is ConsentGateDecision.Accepted
    )

    HealthyCroppingTheme(
        themePreference = effectiveThemePref,
        language = language
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
        ) {
            when (consentDecision) {
                ConsentGateDecision.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }

                is ConsentGateDecision.RequireConsent -> {
                    ConsentGateScreen(
                        language = language,
                        strings = strings,
                        onLanguageChange = { newLang ->
                            scope.launch { languageRepo.setLanguage(newLang) }
                        },
                        onAccept = { analyticsOptIn ->
                            val nowMs = System.currentTimeMillis()
                            val acceptedState = ConsentState(
                                termsVersion = requiredTermsVersion,
                                acceptedAtEpochMs = nowMs,
                                analyticsEnabled = analyticsOptIn
                            )
                            ConsentTelemetryController.sync(
                                context = context.applicationContext,
                                state = acceptedState,
                                requiredVersion = requiredTermsVersion
                            )
                            scope.launch {
                                languageRepo.saveConsentAcceptance(
                                    termsVersion = requiredTermsVersion,
                                    acceptedAtEpochMs = nowMs,
                                    analyticsEnabled = analyticsOptIn
                                )
                            }
                        },
                        onExitApp = {
                            context.findHostActivity()?.finishAffinity()
                        }
                    )
                }

                is ConsentGateDecision.Accepted -> {
                    PostConsentAppContent(
                        authProvider = authProvider,
                        language = language,
                        strings = strings,
                        themePreference = themePreference,
                        languageRepo = languageRepo,
                        showThemePicker = showThemePicker,
                        onShowThemePickerChange = { showThemePicker = it },
                        onPostConsentBootstrap = onPostConsentBootstrap,
                        pendingOpenHistory = pendingOpenHistory,
                        pendingOpenScanId = pendingOpenScanId,
                        pendingFollowUpScanId = pendingFollowUpScanId,
                        pendingOpenFeed = pendingOpenFeed,
                        onConsumeNotificationOpen = onConsumeNotificationOpen,
                        onConsumeFollowUpOpen = onConsumeFollowUpOpen,
                        onConsumeFeedOpen = onConsumeFeedOpen,
                        onLanguageChange = { newLang ->
                            scope.launch { languageRepo.setLanguage(newLang) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PostConsentAppContent(
    authProvider: () -> FirebaseAuth,
    language: AppLanguage,
    strings: UiStrings,
    themePreference: AppThemePreference,
    languageRepo: LanguageRepository,
    showThemePicker: Boolean,
    onShowThemePickerChange: (Boolean) -> Unit,
    onPostConsentBootstrap: suspend (Context) -> Unit,
    pendingOpenHistory: Boolean,
    pendingOpenScanId: String?,
    pendingFollowUpScanId: String?,
    pendingOpenFeed: Boolean,
    onConsumeNotificationOpen: () -> Unit,
    onConsumeFollowUpOpen: () -> Unit,
    onConsumeFeedOpen: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { authProvider() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        onPostConsentBootstrap(context.applicationContext)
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
    LaunchedEffect(user == null) {
        if (user == null) {
            onShowThemePickerChange(false)
        }
    }

    if (user == null) {
        AuthScreen(
            language = language,
            strings = strings,
            onLanguageChange = onLanguageChange,
            onAuthSuccess = {}
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShell(
                userId = uid,
                userName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = user.photoUrl?.toString(),
                language = language,
                strings = strings,
                themePreference = themePreference,
                languageRepo = languageRepo,
                pendingOpenHistory = pendingOpenHistory,
                pendingOpenScanId = pendingOpenScanId,
                pendingFollowUpScanId = pendingFollowUpScanId,
                pendingOpenFeed = pendingOpenFeed,
                onConsumeNotificationOpen = onConsumeNotificationOpen,
                onConsumeFollowUpOpen = onConsumeFollowUpOpen,
                onConsumeFeedOpen = onConsumeFeedOpen,
                onLanguageChange = onLanguageChange,
                onSelectThemePreference = { newPref ->
                    scope.launch { languageRepo.setThemePreference(newPref) }
                },
                onSignOut = {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    userId: String,
    userName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    language: AppLanguage,
    strings: UiStrings,
    themePreference: AppThemePreference,
    languageRepo: LanguageRepository,
    pendingOpenHistory: Boolean,
    pendingOpenScanId: String?,
    pendingFollowUpScanId: String?,
    pendingOpenFeed: Boolean,
    onConsumeNotificationOpen: () -> Unit,
    onConsumeFollowUpOpen: () -> Unit,
    onConsumeFeedOpen: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSelectThemePreference: (AppThemePreference) -> Unit,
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
                    weatherRepository = com.example.data.weather.WeatherRepository.create(app),
                    treatmentPlanRepository = planRepo,
                    farmWeatherCacheDao = roomDb.farmWeatherCacheDao(),
                    forceOfflineCropDiagnosisDemo = true
                )
            }
        }
    )

    LaunchedEffect(language) {
        viewModel.setLanguage(language)
        notificationHelper.ensureChannel(language)
    }

    var canScheduleExactAlarms by remember { mutableStateOf(viewModel.canScheduleExactAlarms()) }
    var pendingNearbyLocationRefresh by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, language) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canScheduleExactAlarms = viewModel.canScheduleExactAlarms()
                if (viewModel.refreshLocationPermissionFlag()) {
                    pendingNearbyLocationRefresh = true
                }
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
    val agriFeedUiState by viewModel.agriFeedUiState.collectAsStateWithLifecycle()
    var hasNotificationPermission by remember {
        mutableStateOf(notificationHelper.hasNotificationPermission())
    }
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
    ) { granted ->
        hasNotificationPermission = granted || notificationHelper.hasNotificationPermission()
        if (hasNotificationPermission) {
            viewModel.onUnifiedNotificationsGranted(language)
        } else {
            viewModel.markNotificationRationaleShown()
        }
    }

    fun maybePromptNotificationPermission(forcePrompt: Boolean = false) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            hasNotificationPermission = hasNotif
            if (hasNotif) {
                viewModel.onUnifiedNotificationsGranted(language)
            } else if (forcePrompt || !notificationRationaleShown) {
                showNotificationRationaleDialog = true
            }
        } else {
            hasNotificationPermission = true
            viewModel.onUnifiedNotificationsGranted(language)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(currentRoute) {
        viewModel.setUserOnScanScreen(currentRoute == ROUTE_SCAN)
    }

    val pullToRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }
    var pullRefreshJob by remember { mutableStateOf<Job?>(null) }
    val isPullToRefreshEnabled = currentRoute == ROUTE_HOME ||
        currentRoute == ROUTE_SCAN ||
        currentRoute == ROUTE_HISTORY ||
        currentRoute == ROUTE_FARMS_GUIDE ||
        currentRoute == ROUTE_FARMS_GUIDE_PATTERN

    val haptic = LocalHapticFeedback.current
    val triggerPullToRefresh: () -> Unit = {
        if (pullRefreshJob?.isActive != true) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            pullRefreshJob = scope.launch {
                isPullRefreshing = true
                try {
                    viewModel.refreshNetworkAndSync(language)
                    viewModel.retryLoadData()
                    if (
                        currentRoute == ROUTE_HOME ||
                        currentRoute == ROUTE_FARMS_GUIDE ||
                        currentRoute == ROUTE_FARMS_GUIDE_PATTERN
                    ) {
                        viewModel.refreshWeather(language, forceRefresh = true)
                    }
                    launch(Dispatchers.IO) {
                        RemoteConfigRepository.shared().fetchAndActivateNonBlocking()
                    }
                    delay(650L)
                    withTimeoutOrNull(3350L) {
                        while (viewModel.isSyncingPending.value || viewModel.weatherUiState.value.isLoading) {
                            delay(100L)
                        }
                    }
                } finally {
                    isPullRefreshing = false
                }
            }
        }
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
    var showTermsAndPrivacyDialog by remember { mutableStateOf(false) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocType?>(null) }
    val userConsentState by viewModel.consentState.collectAsStateWithLifecycle()
    LaunchedEffect(isOnline, language, userConsentState?.termsVersion) {
        if (isOnline && userConsentState?.isAcceptedForVersion() == true) {
            viewModel.syncUserConsentRecord(language)
        }
    }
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

    LaunchedEffect(pendingOpenFeed) {
        if (pendingOpenFeed) {
            if (currentRoute != ROUTE_FEED) {
                navController.navigate(ROUTE_FEED) {
                    launchSingleTop = true
                }
            }
            viewModel.loadAgriFeed(language, forceRefresh = false)
            onConsumeFeedOpen()
        }
    }

    LaunchedEffect(language) {
        viewModel.loadAgriFeed(language, forceRefresh = false)
    }

    val privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL
    val termsOfUseUrl = BuildConfig.TERMS_OF_USE_URL
    val isThemeFullScreen = currentRoute == ROUTE_THEME || currentRoute == ROUTE_ABOUT
    var pendingOpenAddFarm by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isThemeFullScreen,
        drawerContent = {
            AppNavigationDrawerSheet(
                userName = userName,
                userEmail = userEmail,
                userPhotoUrl = userPhotoUrl,
                upcomingReminderCount = upcomingReminders.size,
                currentLanguage = language,
                strings = strings,
                onSelectLanguage = onLanguageChange,
                onOpenNearby = {
                    scope.launch { drawerState.close() }
                    openNearbyScreen()
                },
                onOpenReminderHub = {
                    scope.launch { drawerState.close() }
                    showReminderHub = true
                },
                onOpenThemeAndColour = {
                    scope.launch { drawerState.close() }
                    if (currentRoute != ROUTE_THEME) {
                        navController.navigate(ROUTE_THEME) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenLocalUnits = {
                    scope.launch { drawerState.close() }
                    showLocalUnitsDialog = true
                },
                onOpenTermsAndPrivacy = {
                    scope.launch { drawerState.close() }
                    showTermsAndPrivacyDialog = true
                },
                onOpenAbout = {
                    scope.launch { drawerState.close() }
                    if (currentRoute != ROUTE_ABOUT) {
                        navController.navigate(ROUTE_ABOUT) {
                            launchSingleTop = true
                        }
                    }
                },
                onSignOutClick = {
                    scope.launch { drawerState.close() }
                    showSignOutConfirm = true
                },
                onOpenDebugClassifierEval = if (BuildConfig.DEBUG) {
                    {
                        scope.launch { drawerState.close() }
                        if (!isRunningDebugEval) {
                            isRunningDebugEval = true
                            scope.launch {
                                debugEvalReport = OfflineClassifierEvalHarness.runEvaluation(context)
                                isRunningDebugEval = false
                            }
                        }
                    }
                } else null
            )
        }
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isThemeFullScreen && currentRoute != ROUTE_FEED) {
                    Column {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("top_bar_menu_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Menu,
                                        contentDescription = strings.drawerOpenMenuDesc,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            },
                            title = {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("top_bar_app_title")
                                )
                            },
                            actions = {
                                MainTopBarActions(
                                    unreadFeedCount = agriFeedUiState.unreadCount,
                                    strings = strings,
                                    onOpenFeed = {
                                        if (currentRoute != ROUTE_FEED) {
                                            navController.navigate(ROUTE_FEED) {
                                                launchSingleTop = true
                                            }
                                        }
                                        viewModel.loadAgriFeed(language, forceRefresh = false)
                                    }
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && currentRoute != ROUTE_NEARBY && !isThemeFullScreen) {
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
                if (!isThemeFullScreen) {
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
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (useRail && !isThemeFullScreen) {
                        AppNavigationRail(
                            tabs = tabs,
                            currentRoute = currentRoute,
                            haptic = haptic,
                            onSelectTab = { route -> navigateTab(route) },
                            onLongPressHistory = { showReminderHub = true }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                            .pullToRefresh(
                                state = pullToRefreshState,
                                isRefreshing = isPullRefreshing,
                                enabled = isPullToRefreshEnabled,
                                onRefresh = triggerPullToRefresh
                            )
                            .testTag("main_pull_to_refresh_container")
                    ) {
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
                                        bypassDuplicateCheck = true,
                                        imageSource = prompt.imageSource
                                    )
                                },
                                onDismissDuplicatePrompt = viewModel::dismissDuplicateScanPrompt,
                                onAnalyzePhotoWithSource = { bmp, crop, variety, notes, farm, source ->
                                    viewModel.analyzeCropPhoto(
                                        bitmap = bmp,
                                        cropType = crop,
                                        cropVariety = variety,
                                        farmerNotes = notes,
                                        selectedFarm = farm,
                                        language = language,
                                        imageSource = source
                                    )
                                },
                                onRetrySaveDiagnosis = { viewModel.retrySaveDiagnosis(language) },
                                onCheckIsPlant = { bmp -> viewModel.checkPhotoIsPlant(bmp, language) }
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
                                    },
                                    aiImagePreviewEnabled = remoteConfigSnapshot.aiImagePreviewEnabled,
                                    openAddFarmTrigger = pendingOpenAddFarm,
                                    onConsumeOpenAddFarm = { pendingOpenAddFarm = false }
                                )
                            }
                        composable(ROUTE_NEARBY) {
                            LaunchedEffect(pendingNearbyLocationRefresh) {
                                if (pendingNearbyLocationRefresh) {
                                    pendingNearbyLocationRefresh = false
                                    viewModel.loadNearbyPlaces(language, forceRefresh = true)
                                }
                            }
                            NearbyScreen(
                                uiState = nearbyUiState,
                                strings = strings,
                                language = language,
                                onRefresh = { viewModel.refreshNearbyPlaces(language) },
                                onSelectTypeFilter = viewModel::setNearbyTypeFilter,
                                onSelectRadiusKm = { km -> viewModel.setNearbyRadiusKm(km, language) },
                                onSelectPlace = viewModel::selectNearbyPlace,
                                onPermissionResult = {
                                    pendingNearbyLocationRefresh = false
                                    viewModel.refreshLocationPermissionFlag()
                                    viewModel.loadNearbyPlaces(language, forceRefresh = true)
                                },
                                onClose = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_THEME) {
                            ThemeAndColourScreen(
                                currentPreference = themePreference,
                                strings = strings,
                                onSelectPreference = onSelectThemePreference,
                                onDismiss = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_ABOUT) {
                            AboutScreen(
                                userName = userName,
                                userEmail = userEmail,
                                userPhotoUrl = userPhotoUrl,
                                farmsState = farmsState,
                                localUnitSettings = localUnitSettings,
                                strings = strings,
                                language = language,
                                onBack = { navController.popBackStack() },
                                onAddFarm = {
                                    pendingOpenAddFarm = true
                                    navigateTab(ROUTE_FARMS_GUIDE)
                                }
                            )
                        }
                        composable(ROUTE_FEED) {
                            AgriFeedScreen(
                                uiState = agriFeedUiState,
                                strings = strings,
                                language = language,
                                hasNotificationPermission = hasNotificationPermission,
                                onBack = { navController.popBackStack() },
                                onRefresh = {
                                    viewModel.refreshWeather(language, forceRefresh = true)
                                    viewModel.loadAgriFeed(language, forceRefresh = true)
                                },
                                onSelectCategory = viewModel::selectFeedCategory,
                                onSearchQueryChange = viewModel::updateFeedSearchQuery,
                                onToggleSavedOnly = viewModel::toggleFeedSavedFilter,
                                onToggleLike = viewModel::toggleFeedLike,
                                onToggleBookmark = viewModel::toggleFeedBookmark,
                                onRequestUnifiedNotifications = {
                                    maybePromptNotificationPermission(forcePrompt = true)
                                },
                                onMarkFeedSeen = viewModel::markAllFeedArticlesSeen,
                                modifier = Modifier.statusBarsPadding()
                            )
                        }
                    }
                    PullToRefreshDefaults.Indicator(
                        state = pullToRefreshState,
                        isRefreshing = isPullRefreshing,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .testTag("main_pull_to_refresh_indicator")
                    )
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
                            hasNotificationPermission = true
                            viewModel.onUnifiedNotificationsGranted(language)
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

    if (showTermsAndPrivacyDialog) {
        TermsAndPrivacyDialog(
            consentState = userConsentState ?: ConsentState(),
            language = language,
            strings = strings,
            onToggleAnalytics = { enabled ->
                viewModel.setAnalyticsConsentEnabled(enabled)
            },
            onOpenTermsOfUse = {
                showTermsAndPrivacyDialog = false
                activeLegalDoc = LegalDocType.TERMS_OF_USE
            },
            onOpenPrivacyPolicy = {
                showTermsAndPrivacyDialog = false
                activeLegalDoc = LegalDocType.PRIVACY_POLICY
            },
            onWithdrawConsent = {
                showTermsAndPrivacyDialog = false
                viewModel.openAccountDeletionDialog()
            },
            onDismiss = { showTermsAndPrivacyDialog = false }
        )
    }

    activeLegalDoc?.let { docType ->
        LegalDocumentDialog(
            docType = docType,
            initialLanguage = language,
            strings = strings,
            webUrl = if (docType == LegalDocType.PRIVACY_POLICY) privacyPolicyUrl else termsOfUseUrl,
            onOpenWebUrl = { url -> openExternalWebUrl(context, url) },
            onDismiss = { activeLegalDoc = null }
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
    unreadFeedCount: Int,
    strings: UiStrings,
    onOpenFeed: () -> Unit
) {
    IconButton(
        onClick = onOpenFeed,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("top_bar_feed_button")
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Newspaper,
                contentDescription = strings.feedOpenDesc,
                tint = MaterialTheme.colorScheme.onSurface
            )
            if (unreadFeedCount > 0) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("top_bar_feed_badge")
                ) {
                    Text(
                        text = if (unreadFeedCount > 99) "99+" else "$unreadFeedCount",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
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
    val accountDeletionUrl = BuildConfig.ACCOUNT_DELETION_URL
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
                if (state !is AccountDeletionUiState.InProgress && BuildConfig.LEGAL_WEB_LINK_ENABLED) {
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

