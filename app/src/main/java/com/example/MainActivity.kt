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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.warmUpAppCheck
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.location.NearbyLocatorService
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
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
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

private const val ROUTE_HOME = "home"
private const val ROUTE_SCAN = "scan"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_FARMS_GUIDE = "farms_guide"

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
    val activeRemindersByScanId by viewModel.activeRemindersByScanId.collectAsStateWithLifecycle()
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

    val initialPermissionsPrompted by languageRepo.initialPermissionsPromptedFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val initialPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        scope.launch {
            languageRepo.markInitialPermissionsPrompted()
        }
        val locationGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locationGranted) {
            viewModel.preloadNearbyIfNeeded(language)
        }
    }

    LaunchedEffect(initialPermissionsPrompted) {
        if (initialPermissionsPrompted == false) {
            val missingPermissions = buildList {
                val hasFine = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasFine && !hasCoarse) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotif = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotif) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            if (missingPermissions.isNotEmpty()) {
                initialPermissionLauncher.launch(missingPermissions.toTypedArray())
            } else {
                languageRepo.markInitialPermissionsPrompted()
                viewModel.preloadNearbyIfNeeded(language)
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

    val topAuraColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawWithCache {
                val auraBrush = Brush.radialGradient(
                    colors = listOf(topAuraColor, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.06f),
                    radius = size.width * 0.72f
                )
                onDrawBehind {
                    drawCircle(brush = auraBrush)
                }
            }
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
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
                            NetworkStatusPill(
                                isOnline = isOnline,
                                pendingCount = pendingScans.size,
                                isSyncing = isSyncingPending,
                                strings = strings,
                                onClick = { viewModel.refreshNetworkAndSync(language) }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            LanguageTogglePill(
                                currentLanguage = language,
                                strings = strings,
                                onSelectLanguage = onLanguageChange
                            )
                            IconButton(
                                onClick = onOpenThemePicker,
                                modifier = Modifier.testTag("theme_customizer_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.Palette,
                                    contentDescription = strings.themeCustomizeContentDesc,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { showSignOutConfirm = true },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.LogOut,
                                    contentDescription = strings.signOut,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        )
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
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
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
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
                                val selected = currentRoute == tab.route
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
                                    modifier = Modifier.testTag(tab.tag)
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
                                onAddReminderClick = { showHomeReminderPicker = true }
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
                                onTakeFollowUpScan = { scan ->
                                    viewModel.startFollowUpScan(scan)
                                },
                                onOpenHistoryScan = { followUp ->
                                    viewModel.selectHistoryScan(followUp)
                                    navigateTab(ROUTE_HISTORY)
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
                                beforeAfterState = beforeAfterState,
                                onSyncBeforeAfter = viewModel::syncBeforeAfterForScan,
                                onSelectAfterPhotoUri = { scan, uri ->
                                    viewModel.uploadActualAfterPhotoFromUri(context, uri, scan, language)
                                },
                                onRemoveAfterPhoto = viewModel::removeActualAfterPhoto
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
                                onTakeFollowUpScan = { parentScan ->
                                    viewModel.startFollowUpScan(parentScan)
                                    navigateTab(ROUTE_SCAN)
                                },
                                activeRemindersByScanId = activeRemindersByScanId,
                                beforeAfterState = beforeAfterState,
                                onSyncBeforeAfter = viewModel::syncBeforeAfterForScan,
                                onSelectAfterPhotoUri = { scan, uri ->
                                    viewModel.uploadActualAfterPhotoFromUri(context, uri, scan, language)
                                },
                                onRemoveAfterPhoto = viewModel::removeActualAfterPhoto
                            )
                        }
                        composable(ROUTE_FARMS_GUIDE) {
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
                                }
                            )
                        }
                    }
                }
            }
            }
        }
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
        SetCareReminderDialog(
            scan = homeReminderScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            onDismiss = { homeReminderTargetScan = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                viewModel.scheduleCareReminder(
                    scan = homeReminderScan,
                    triggerAtEpochMs = triggerAtMs,
                    repeatRule = repeatRule,
                    customIntervalDays = customDays,
                    note = note,
                    language = language
                )
                homeReminderTargetScan = null
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(strings.signOutConfirmTitle) },
            text = { Text(strings.signOutConfirmBody) },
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
