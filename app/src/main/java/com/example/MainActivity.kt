package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.warmUpAppCheck
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.ScanRecord
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.PendingScanQueue
import com.example.data.repository.AppThemePreference
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ReminderRepository
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor
import com.example.notifications.ScanNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.ConnectivityStatusStrip
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.NetworkStatusPill
import com.example.ui.components.QuickReminderScanPickerDialog
import com.example.ui.components.ReminderHubSheet
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.AppIcons
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.resolveEffectiveThemePreference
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ROUTE_HOME = "home"
private const val ROUTE_SCAN = "scan"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_FARMS_GUIDE = "farms_guide"
private const val ROUTE_FARMS_GUIDE_PATTERN = "$ROUTE_FARMS_GUIDE?scanId={scanId}"
private const val ROUTE_NEARBY = "nearby"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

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
                }
            }
            HealthyCroppingRoot(
                pendingOpenHistory = openHistoryFlag,
                pendingOpenScanId = openScanId,
                onConsumeNotificationOpen = {
                    openHistoryFlag = false
                    openScanId = null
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
        val shouldOpenHistory = intent.getBooleanExtra(ScanNotificationHelper.EXTRA_OPEN_HISTORY, false)
        val scanId = intent.getStringExtra(ScanNotificationHelper.EXTRA_OPEN_SCAN_ID)
        if (shouldOpenHistory || !scanId.isNullOrBlank()) {
            openHistoryFlag = true
            openScanId = scanId
        }
    }
}

@Composable
fun HealthyCroppingRoot(
    auth: FirebaseAuth = Firebase.auth,
    pendingOpenHistory: Boolean = false,
    pendingOpenScanId: String? = null,
    onConsumeNotificationOpen: () -> Unit = {}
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
                    onConsumeNotificationOpen = onConsumeNotificationOpen,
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
    onConsumeNotificationOpen: () -> Unit,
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
                MainViewModel(
                    repository = FarmAndScanRepository(
                        db = db,
                        isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                        scanCacheDao = roomDb.scanCacheDao(),
                        farmCacheDao = roomDb.farmCacheDao()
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
                    appContext = app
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

    // Request ONLY notification permission on initial login; location permission is requested when opening Nearby.
    val initialPermissionsPrompted by languageRepo.initialPermissionsPromptedFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val initialNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            languageRepo.markInitialPermissionsPrompted()
        }
    }

    LaunchedEffect(initialPermissionsPrompted) {
        if (initialPermissionsPrompted == false) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) {
                    initialNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    languageRepo.markInitialPermissionsPrompted()
                }
            } else {
                languageRepo.markInitialPermissionsPrompted()
            }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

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
                nearbyAgroPlaces = selected.nearbyAgroPlaces.ifEmpty { remote.nearbyAgroPlaces },
                locationLabel = selected.locationLabel ?: remote.locationLabel
            )
        }
    }
    var showReminderHub by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<CareReminder?>(null) }
    var showHomeReminderPicker by remember { mutableStateOf(false) }
    var homeReminderTargetScan by remember { mutableStateOf<ScanRecord?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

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
        listOf(
            NavTab(ROUTE_HOME, strings.navHome, AppIcons.HomeFilled, AppIcons.Home, "nav_home"),
            NavTab(ROUTE_SCAN, strings.navScan, AppIcons.CameraFilled, AppIcons.Camera, "nav_scan"),
            NavTab(ROUTE_HISTORY, strings.navHistory, AppIcons.HistoryFilled, AppIcons.History, "nav_history"),
            NavTab(ROUTE_FARMS_GUIDE, strings.navFarmsAndGuide, AppIcons.FarmsFilled, AppIcons.Farms, "nav_farms_guide")
        )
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
        viewModel.loadNearbyPlaces(language, forceRefresh = false)
        if (currentRoute != ROUTE_NEARBY) {
            navController.navigate(ROUTE_NEARBY) {
                launchSingleTop = true
            }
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

    val haptic = LocalHapticFeedback.current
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
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline
                                ),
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
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            fun longPressModifierFor(route: String): Modifier = if (route == ROUTE_HISTORY) {
                                Modifier.pointerInput(route) {
                                    val timeoutMs = viewConfiguration.longPressTimeoutMillis
                                    awaitEachGesture {
                                        val down = awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Initial
                                        )
                                        val downTime = System.currentTimeMillis()
                                        var stillDown = true
                                        var longPressed = false
                                        while (stillDown) {
                                            val remaining = (timeoutMs - (System.currentTimeMillis() - downTime))
                                                .coerceAtLeast(1L)
                                            val event = withTimeoutOrNull(remaining) {
                                                awaitPointerEvent(pass = PointerEventPass.Initial)
                                            }
                                            if (event == null) {
                                                longPressed = true
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showReminderHub = true
                                                break
                                            }
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null ||
                                                !change.pressed ||
                                                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                            ) {
                                                stillDown = false
                                            }
                                        }
                                        if (longPressed) {
                                            while (true) {
                                                val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                                ev.changes.forEach { it.consume() }
                                                if (ev.changes.none { it.pressed }) break
                                            }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }

                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab.route == ROUTE_FARMS_GUIDE && currentRoute.startsWith(ROUTE_FARMS_GUIDE))
                                val longPressModifier = longPressModifierFor(tab.route)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(25.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = longPressModifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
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
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab.route == ROUTE_FARMS_GUIDE && currentRoute.startsWith(ROUTE_FARMS_GUIDE))
                                val railLongPress = if (tab.route == ROUTE_HISTORY) {
                                    Modifier.pointerInput(tab.route) {
                                        val timeoutMs = viewConfiguration.longPressTimeoutMillis
                                        awaitEachGesture {
                                            val down = awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial
                                            )
                                            val downTime = System.currentTimeMillis()
                                            var stillDown = true
                                            var longPressed = false
                                            while (stillDown) {
                                                val remaining = (timeoutMs - (System.currentTimeMillis() - downTime))
                                                    .coerceAtLeast(1L)
                                                val event = withTimeoutOrNull(remaining) {
                                                    awaitPointerEvent(pass = PointerEventPass.Initial)
                                                }
                                                if (event == null) {
                                                    longPressed = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    showReminderHub = true
                                                    break
                                                }
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null ||
                                                    !change.pressed ||
                                                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                                ) {
                                                    stillDown = false
                                                }
                                            }
                                            if (longPressed) {
                                                while (true) {
                                                    val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                                    ev.changes.forEach { it.consume() }
                                                    if (ev.changes.none { it.pressed }) break
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(25.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = railLongPress.testTag(tab.tag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME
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
                                onOpenReminderHub = { showReminderHub = true }
                            )
                        }
                        composable(ROUTE_SCAN) {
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
                                },
                                onOpenNearby = { openNearbyScreen() }
                            )
                        }
                        composable(ROUTE_HISTORY) {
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
                                },
                                onOpenReminderHub = { showReminderHub = true },
                                onOpenNearby = { openNearbyScreen() }
                            )
                        }
                        composable(
                            route = ROUTE_FARMS_GUIDE_PATTERN,
                            arguments = listOf(
                                navArgument("scanId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { backStack ->
                            val preselectedScanId = backStack.arguments?.getString("scanId")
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
    onSignOutClick: () -> Unit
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
                modifier = Modifier.testTag("top_bar_more_button")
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
            }
        }
        IconButton(
            onClick = onSignOutClick,
            modifier = Modifier.testTag("sign_out_button")
        ) {
            Icon(
                imageVector = AppIcons.LogOut,
                contentDescription = strings.signOut,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
