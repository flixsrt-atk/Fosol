package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.AnalyticsEvents
import com.example.data.location.LocationIssueReason
import com.example.data.location.NearbyLocatorService
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.AppEmptyOrErrorStateCard
import com.example.ui.components.FreeInteractiveMap
import com.example.ui.components.SkeletonScanList
import com.example.ui.components.localizeDigits
import com.example.ui.theme.AppIcons
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.viewmodel.NearbyPlacesUiState

enum class NearbyViewMode {
    MAP,
    LIST
}

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    language: AppLanguage,
    onRefresh: () -> Unit,
    onSelectTypeFilter: (PlaceType?) -> Unit,
    onSelectRadiusKm: (Int) -> Unit,
    onSelectPlace: (NearbyPlace?) -> Unit,
    onPermissionResult: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialViewMode: NearbyViewMode = NearbyViewMode.MAP,
    autoRequestPermissionOnOpen: Boolean = false
) {
    val context = LocalContext.current
    var showLocationRationaleDialog by remember { mutableStateOf(false) }
    var mapRefreshTrigger by remember { mutableIntStateOf(0) }
    var wasLoading by remember { mutableStateOf(uiState.isLoading) }

    LaunchedEffect(uiState.isLoading) {
        if (wasLoading && !uiState.isLoading && !uiState.fromOfflineCache) {
            mapRefreshTrigger++
        }
        wasLoading = uiState.isLoading
    }

    BackHandler(onBack = onClose)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionResult()
    }

    var askedPreciseUpgradeOnce by remember { mutableStateOf(false) }

    fun launchOsLocationPermission() {
        runCatching {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val openLocationSettings = {
        val locationIntent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { context.startActivity(locationIntent); true }.getOrDefault(false)
        if (!started) {
            openAppLocationSettings(context)
        }
    }

    val requestPrecisePermission = {
        if (!askedPreciseUpgradeOnce) {
            askedPreciseUpgradeOnce = true
            launchOsLocationPermission()
        } else {
            openAppLocationSettings(context)
        }
    }

    val localizedPlacesCount = remember(uiState.filteredPlaces.size, strings, language) {
        localizeDigits(
            String.format(strings.nearbyPlacesCountFmt, uiState.filteredPlaces.size),
            language
        )
    }

    val resetFiltersAndWiden = {
        onSelectTypeFilter(null)
        onSelectRadiusKm(15)
    }

    val openGoogleMapsClick = {
        val query = externalMapsQueryForFilter(uiState.selectedTypeFilter, uiState.locationLabel)
        val (primary, fallback) = NearbyLocatorService.buildMapsQueryIntent(
            query = query,
            lat = uiState.userLatitude,
            lon = uiState.userLongitude
        )
        NearbyLocatorService.launchMapsIntent(context, primary, fallback)
    }

    if (showLocationRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showLocationRationaleDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("nearby_location_rationale_dialog"),
            icon = {
                Icon(
                    imageVector = AppIcons.MapPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.permLocationTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(strings.permLocationDesc)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLocationRationaleDialog = false
                        launchOsLocationPermission()
                    },
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("location_rationale_confirm_button")
                ) {
                    Text(strings.permAllowBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLocationRationaleDialog = false },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("location_rationale_dismiss_button")
                ) {
                    Text(strings.permNotNowBtn)
                }
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("nearby_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isExpanded = maxWidth >= 840.dp
        val availableHeight = maxHeight

        Column(
            modifier = Modifier
                .widthIn(max = if (isExpanded) 1240.dp else 820.dp)
                .fillMaxSize()
                .padding(horizontal = if (isExpanded) 16.dp else 0.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header Row: Close + Title + Refresh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isExpanded) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("nearby_close_button")
                ) {
                    Icon(
                        imageVector = AppIcons.ArrowBack,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyScreenTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleParts = listOfNotNull(
                        uiState.locationLabel?.takeIf { it.isNotBlank() },
                        localizedPlacesCount
                    )
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        mapRefreshTrigger++
                        onRefresh()
                    },
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("nearby_refresh_button")
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = AppIcons.Refresh,
                            contentDescription = strings.nearbyRefreshContentDesc,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Location Permission Card (borderless tonal container; rationale shown on click)
            if (!uiState.hasLocationPermission) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isExpanded) 0.dp else 14.dp)
                        .testTag("nearby_permission_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.MapPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.nearbyPermissionRequiredTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = strings.nearbyPermissionRequiredDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Button(
                            onClick = { showLocationRationaleDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = appPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("nearby_allow_location_button")
                        ) {
                            Text(
                                text = strings.nearbyAllowLocationBtn,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (isExpanded) {
                NearbyStatusBanners(
                    uiState = uiState,
                    strings = strings,
                    onOpenLocationSettings = openLocationSettings,
                    onRequestPrecisePermission = requestPrecisePermission,
                    onRefresh = {
                        mapRefreshTrigger++
                        onRefresh()
                    }
                )

                NearbyFilterAndRadiusRows(
                    uiState = uiState,
                    strings = strings,
                    language = language,
                    onSelectTypeFilter = onSelectTypeFilter,
                    onSelectRadiusKm = onSelectRadiusKm
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NearbyMapContent(
                        uiState = uiState,
                        strings = strings,
                        language = language,
                        refreshToken = mapRefreshTrigger,
                        onSelectPlace = onSelectPlace,
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = standardTonalSurfaceColor(),
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .testTag("nearby_expanded_list_pane")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.nearbyExpandedListTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = elevatedTonalSurfaceColor()
                                ) {
                                    Text(
                                        text = localizedPlacesCount,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            NearbyListContent(
                                uiState = uiState,
                                strings = strings,
                                language = language,
                                onSelectPlace = onSelectPlace,
                                onViewOnMaps = { place ->
                                    val (primary, fallback) = NearbyLocatorService.buildMapsPlaceIntent(place)
                                    NearbyLocatorService.launchMapsIntent(
                                        context,
                                        primary,
                                        fallback,
                                        NearbyLocatorService.buildMapsPlaceWebUri(place)
                                    )
                                },
                                onNavigatePlace = { place ->
                                    val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(place)
                                    NearbyLocatorService.launchMapsIntent(
                                        context,
                                        primary,
                                        fallback,
                                        NearbyLocatorService.buildMapsNavigateWebUri(place)
                                    )
                                },
                                onCallPhone = { place, phone ->
                                    if (place.type == PlaceType.KRISHI_OFFICE) {
                                        AnalyticsEvents.logCallOfficerClicked()
                                    }
                                    dialPhone(context, phone)
                                },
                                onResetFilters = resetFiltersAndWiden,
                                onRetry = onRefresh,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }

                FilledTonalButton(
                    onClick = openGoogleMapsClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("nearby_open_google_maps_button")
                ) {
                    Icon(
                        imageVector = AppIcons.ExternalLink,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.nearbyOpenGoogleMapsBtn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                // 2.7 Compact Phone Layout: Interactive Map behind BottomSheetScaffold list + pinned bottom CTA
                val scaffoldState = rememberBottomSheetScaffoldState()
                val sheetPeek = (availableHeight * 0.42f).coerceIn(210.dp, 360.dp)

                BottomSheetScaffold(
                    scaffoldState = scaffoldState,
                    sheetPeekHeight = sheetPeek,
                    sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    sheetContainerColor = MaterialTheme.colorScheme.surface,
                    sheetShadowElevation = 6.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    sheetDragHandle = { BottomSheetDefaults.DragHandle() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    sheetContent = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 14.dp)
                                .testTag("nearby_bottom_sheet"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.nearbyBottomSheetPlacesTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = standardTonalSurfaceColor()
                                ) {
                                    Text(
                                        text = localizedPlacesCount,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            NearbyStatusBanners(
                                uiState = uiState,
                                strings = strings,
                                onOpenLocationSettings = openLocationSettings,
                                onRequestPrecisePermission = requestPrecisePermission,
                                onRefresh = {
                                    mapRefreshTrigger++
                                    onRefresh()
                                }
                            )

                            NearbyFilterAndRadiusRows(
                                uiState = uiState,
                                strings = strings,
                                language = language,
                                onSelectTypeFilter = onSelectTypeFilter,
                                onSelectRadiusKm = onSelectRadiusKm
                            )

                            val selectedPlace = uiState.selectedPlace
                            if (selectedPlace != null) {
                                SelectedPlaceDetailCard(
                                    place = selectedPlace,
                                    strings = strings,
                                    language = language,
                                    onDismiss = { onSelectPlace(null) },
                                    onViewOnMaps = {
                                        val (primary, fallback) = NearbyLocatorService.buildMapsPlaceIntent(selectedPlace)
                                        NearbyLocatorService.launchMapsIntent(
                                            context,
                                            primary,
                                            fallback,
                                            NearbyLocatorService.buildMapsPlaceWebUri(selectedPlace)
                                        )
                                    },
                                    onNavigate = {
                                        val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(selectedPlace)
                                        NearbyLocatorService.launchMapsIntent(
                                            context,
                                            primary,
                                            fallback,
                                            NearbyLocatorService.buildMapsNavigateWebUri(selectedPlace)
                                        )
                                    },
                                    onCall = { phone ->
                                        if (selectedPlace.type == PlaceType.KRISHI_OFFICE) {
                                            AnalyticsEvents.logCallOfficerClicked()
                                        }
                                        dialPhone(context, phone)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                NearbyListContent(
                                    uiState = uiState,
                                    strings = strings,
                                    language = language,
                                    onSelectPlace = { place -> onSelectPlace(place) },
                                    onViewOnMaps = { place ->
                                        val (primary, fallback) = NearbyLocatorService.buildMapsPlaceIntent(place)
                                        NearbyLocatorService.launchMapsIntent(
                                            context,
                                            primary,
                                            fallback,
                                            NearbyLocatorService.buildMapsPlaceWebUri(place)
                                        )
                                    },
                                    onNavigatePlace = { place ->
                                        val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(place)
                                        NearbyLocatorService.launchMapsIntent(
                                            context,
                                            primary,
                                            fallback,
                                            NearbyLocatorService.buildMapsNavigateWebUri(place)
                                        )
                                    },
                                    onCallPhone = { place, phone ->
                                        if (place.type == PlaceType.KRISHI_OFFICE) {
                                            AnalyticsEvents.logCallOfficerClicked()
                                        }
                                        dialPhone(context, phone)
                                    },
                                    onResetFilters = resetFiltersAndWiden,
                                    onRetry = onRefresh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 360.dp)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 12.dp)
                    ) {
                        NearbyMapContent(
                            uiState = uiState,
                            strings = strings,
                            language = language,
                            refreshToken = mapRefreshTrigger,
                            onSelectPlace = onSelectPlace,
                            showSelectedPlaceOverlay = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    if (uiState.selectedPlace == null) {
                        Button(
                            onClick = openGoogleMapsClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = appPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("nearby_open_google_maps_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.ExternalLink,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.nearbyOpenGoogleMapsBtn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = openGoogleMapsClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = appTonalButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("nearby_open_google_maps_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.ExternalLink,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.nearbyOpenGoogleMapsBtn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyStatusBanners(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    onOpenLocationSettings: () -> Unit,
    onRequestPrecisePermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val showLocationBanner = uiState.isApproximateLocation ||
        (uiState.hasLocationPermission && !uiState.isSystemLocationEnabled) ||
        uiState.isApproximatePermissionOnly

    if (showLocationBanner) {
        val (bannerText, actionLabel, actionTag, onAction, actionEnabled) = when {
            uiState.locationIssue == LocationIssueReason.SYSTEM_LOCATION_OFF || !uiState.isSystemLocationEnabled -> {
                BannerActionSpec(
                    text = strings.nearbyGpsOffBanner,
                    actionLabel = strings.nearbyTurnOnGpsBtn,
                    actionTag = "nearby_location_settings_button",
                    onAction = onOpenLocationSettings,
                    enabled = true
                )
            }
            uiState.locationIssue == LocationIssueReason.APPROXIMATE_PERMISSION_ONLY || uiState.isApproximatePermissionOnly -> {
                BannerActionSpec(
                    text = strings.nearbyApproxPermissionBanner,
                    actionLabel = strings.nearbyAllowPreciseBtn,
                    actionTag = "nearby_location_permission_upgrade_button",
                    onAction = onRequestPrecisePermission,
                    enabled = true
                )
            }
            uiState.locationIssue == LocationIssueReason.WEAK_OR_UNAVAILABLE_SIGNAL -> {
                BannerActionSpec(
                    text = strings.nearbyWeakGpsSignalBanner,
                    actionLabel = strings.nearbyRefreshGpsBtn,
                    actionTag = "nearby_banner_refresh_button",
                    onAction = onRefresh,
                    enabled = !uiState.isLoading
                )
            }
            else -> {
                BannerActionSpec(
                    text = strings.nearbyApproxLocationBanner,
                    actionLabel = strings.nearbyRefreshGpsBtn,
                    actionTag = "nearby_banner_refresh_button",
                    onAction = onRefresh,
                    enabled = !uiState.isLoading
                )
            }
        }
        NearbyStatusBanner(
            icon = AppIcons.AlertTriangle,
            text = bannerText,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            tag = "nearby_approximate_banner",
            actionLabel = actionLabel,
            actionTag = actionTag,
            onAction = onAction,
            actionEnabled = actionEnabled
        )
    }

    if (uiState.fromOfflineCache) {
        NearbyStatusBanner(
            icon = AppIcons.CloudOff,
            text = strings.nearbyOfflineCacheNotice,
            containerColor = standardTonalSurfaceColor(),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconTint = MaterialTheme.colorScheme.primary,
            tag = "nearby_offline_cache_banner"
        )
    }

    if (uiState.usingFallbackOffices) {
        NearbyStatusBanner(
            icon = AppIcons.AlertTriangle,
            text = strings.nearbyFallbackDirectoryBanner,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            tag = "nearby_fallback_directory_banner"
        )
    }
}

@Composable
private fun NearbyFilterAndRadiusRows(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    language: AppLanguage,
    onSelectTypeFilter: (PlaceType?) -> Unit,
    onSelectRadiusKm: (Int) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            val allSel = uiState.selectedTypeFilter == null
            FilterChip(
                selected = allSel,
                onClick = { onSelectTypeFilter(null) },
                colors = appFilterChipColors(),
                border = appFilterChipBorder(allSel),
                label = { Text(strings.nearbyFilterAll) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("nearby_filter_all")
            )
        }
        items(PlaceType.entries) { placeType ->
            val sel = uiState.selectedTypeFilter == placeType
            FilterChip(
                selected = sel,
                onClick = { onSelectTypeFilter(placeType) },
                colors = appFilterChipColors(),
                border = appFilterChipBorder(sel),
                label = { Text(placeTypeLabel(placeType, strings)) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("nearby_filter_${placeType.name.lowercase()}")
            )
        }
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Text(
                text = strings.nearbyDistanceRadiusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
        items(listOf(3, 5, 10, 15)) { km ->
            val sel = uiState.radiusKm == km
            val kmText = localizeDigits(
                String.format(strings.nearbyDistanceKmFmt, km),
                language
            )
            FilterChip(
                selected = sel,
                onClick = { onSelectRadiusKm(km) },
                colors = appFilterChipColors(),
                border = appFilterChipBorder(sel),
                label = {
                    Text(
                        text = kmText
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("nearby_radius_$km")
            )
        }
    }
}

private data class BannerActionSpec(
    val text: String,
    val actionLabel: String,
    val actionTag: String,
    val onAction: () -> Unit,
    val enabled: Boolean
)

@Composable
private fun NearbyStatusBanner(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    iconTint: Color = contentColor,
    actionLabel: String? = null,
    actionTag: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = if (actionLabel != null) 4.dp else 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    enabled = actionEnabled,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .let { mod -> if (actionTag != null) mod.testTag(actionTag) else mod }
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (actionEnabled) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

private fun openAppLocationSettings(context: Context) {
    val appSettingsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        "package:${context.packageName}".toUri()
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(appSettingsIntent) }
}

@Composable
private fun NearbyMapContent(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    language: AppLanguage,
    refreshToken: Int,
    onSelectPlace: (NearbyPlace?) -> Unit,
    modifier: Modifier = Modifier,
    showSelectedPlaceOverlay: Boolean = true
) {
    val context = LocalContext.current

    Box(modifier = modifier) {
        FreeInteractiveMap(
            places = uiState.filteredPlaces,
            selectedPlace = uiState.selectedPlace,
            userLatitude = uiState.userLatitude,
            userLongitude = uiState.userLongitude,
            radiusKm = uiState.radiusKm,
            strings = strings,
            onSelectPlace = onSelectPlace,
            refreshToken = refreshToken,
            modifier = Modifier.fillMaxSize()
        )

        val selectedPlace = uiState.selectedPlace
        if (showSelectedPlaceOverlay && selectedPlace != null) {
            SelectedPlaceDetailCard(
                place = selectedPlace,
                strings = strings,
                language = language,
                onDismiss = { onSelectPlace(null) },
                onViewOnMaps = {
                    val (primary, fallback) = NearbyLocatorService.buildMapsPlaceIntent(selectedPlace)
                    NearbyLocatorService.launchMapsIntent(
                        context,
                        primary,
                        fallback,
                        NearbyLocatorService.buildMapsPlaceWebUri(selectedPlace)
                    )
                },
                onNavigate = {
                    val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(selectedPlace)
                    NearbyLocatorService.launchMapsIntent(
                        context,
                        primary,
                        fallback,
                        NearbyLocatorService.buildMapsNavigateWebUri(selectedPlace)
                    )
                },
                onCall = { phone ->
                    if (selectedPlace.type == PlaceType.KRISHI_OFFICE) {
                        AnalyticsEvents.logCallOfficerClicked()
                    }
                    dialPhone(context, phone)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 60.dp)
            )
        }
    }
}

@Composable
private fun NearbyListContent(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    language: AppLanguage,
    onSelectPlace: (NearbyPlace) -> Unit,
    onViewOnMaps: (NearbyPlace) -> Unit,
    onNavigatePlace: (NearbyPlace) -> Unit,
    onCallPhone: (NearbyPlace, String) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val showDirectoryFallback = uiState.filteredPlaces.isEmpty() &&
        (uiState.usingFallbackOffices || uiState.places.isEmpty() || uiState.selectedTypeFilter == PlaceType.KRISHI_OFFICE)
    when {
        uiState.isLoading && uiState.filteredPlaces.isEmpty() -> {
            SkeletonScanList(
                count = 3,
                modifier = modifier.testTag("nearby_loading_skeleton")
            )
        }
        !uiState.errorMessage.isNullOrBlank() && uiState.filteredPlaces.isEmpty() -> {
            AppEmptyOrErrorStateCard(
                icon = AppIcons.AlertTriangle,
                message = uiState.errorMessage,
                actionLabel = strings.retryButton,
                actionTag = "nearby_retry_button",
                isError = true,
                onAction = onRetry,
                modifier = modifier.testTag("nearby_error_card")
            )
        }
        showDirectoryFallback -> {
            DaeDirectoryFallbackCard(
                strings = strings,
                showResetFilters = uiState.places.isNotEmpty() &&
                    (uiState.selectedTypeFilter != null || uiState.radiusKm < 15),
                resetFiltersLabel = localizeDigits(strings.nearbyResetFiltersBtn, language),
                onOpenWebsite = {
                    val webIntent = Intent(Intent.ACTION_VIEW, "https://dae.gov.bd".toUri()).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(webIntent) }
                },
                onCallKrishi = { dialPhone(context, "16123") },
                onResetFilters = onResetFilters,
                modifier = modifier
            )
        }
        uiState.filteredPlaces.isEmpty() -> {
            AppEmptyOrErrorStateCard(
                icon = AppIcons.MapPin,
                message = "${strings.nearbyEmptyFilterTitle} - ${strings.nearbyEmptyFilterDesc}",
                actionLabel = localizeDigits(strings.nearbyResetFiltersBtn, language),
                actionTag = "nearby_clear_filters_button",
                onAction = onResetFilters,
                modifier = modifier.testTag("nearby_empty_filter_state")
            )
        }
        else -> {
            LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.filteredPlaces, key = { it.id }) { place ->
                    NearbyPlaceCard(
                        place = place,
                        isSelected = uiState.selectedPlace?.id == place.id,
                        strings = strings,
                        language = language,
                        onClick = { onSelectPlace(place) },
                        onViewOnMaps = { onViewOnMaps(place) },
                        onNavigate = { onNavigatePlace(place) },
                        onCall = { phone -> onCallPhone(place, phone) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DaeDirectoryFallbackCard(
    strings: UiStrings,
    showResetFilters: Boolean,
    resetFiltersLabel: String,
    onOpenWebsite: () -> Unit,
    onCallKrishi: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = standardTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("nearby_dae_directory_fallback_card")
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.AgroOffice,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.nearbyFallbackDirectoryBanner,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            FilledTonalButton(
                onClick = onOpenWebsite,
                shape = RoundedCornerShape(14.dp),
                colors = appTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("nearby_dae_website_btn")
            ) {
                Icon(
                    imageVector = AppIcons.ExternalLink,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.nearbyDaeWebsiteBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onCallKrishi,
                shape = RoundedCornerShape(14.dp),
                colors = appOutlinedButtonColors(),
                border = appOutlinedButtonBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("nearby_call_krishi_16123_btn")
            ) {
                Icon(
                    imageVector = AppIcons.Phone,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.escalateCallKrishiCenterBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showResetFilters) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                        .testTag("nearby_clear_filters_button")
                ) {
                    Text(resetFiltersLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyPlaceCard(
    place: NearbyPlace,
    isSelected: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onClick: () -> Unit,
    onViewOnMaps: () -> Unit,
    onNavigate: () -> Unit,
    onCall: (String) -> Unit
) {
    val distanceLabel = remember(place.distanceMeters, language) {
        localizeDigits(
            NearbyLocatorService.formatDistanceMeters(place.distanceMeters, language),
            language
        )
    }
    val (badgeBg, badgeFg) = placeBadgeColors(place.type)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (isSelected) appCardBorder(accent = true) else actionCardBorder(),
        tonalElevation = if (isSelected) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("nearby_place_card_${place.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = placeTypeLabel(place.type, strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = distanceLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (place.isFallbackReference) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("nearby_fallback_badge_${place.id}")
                ) {
                    Text(
                        text = strings.nearbyFallbackBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (!place.sourceLabel.isNullOrBlank()) {
                Text(
                    text = place.sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("nearby_source_label_${place.id}")
                )
            }

            if (!place.address.isNullOrBlank()) {
                Text(
                    text = "${strings.nearbyAddressLabel}: ${place.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = onNavigate,
                    shape = RoundedCornerShape(12.dp),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("nearby_place_navigate_${place.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.nearbyNavigateBtn, style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = onViewOnMaps,
                    shape = RoundedCornerShape(12.dp),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("nearby_place_view_maps_${place.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.ExternalLink,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.nearbyViewOnMapsBtn, style = MaterialTheme.typography.labelMedium)
                }
                if (!place.phone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onCall(place.phone) },
                        shape = RoundedCornerShape(12.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("nearby_place_call_${place.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = place.phone,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedPlaceDetailCard(
    place: NearbyPlace,
    strings: UiStrings,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onViewOnMaps: () -> Unit,
    onNavigate: () -> Unit,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val distanceLabel = remember(place.distanceMeters, language) {
        localizeDigits(
            NearbyLocatorService.formatDistanceMeters(place.distanceMeters, language),
            language
        )
    }
    val (badgeBg, badgeFg) = placeBadgeColors(place.type)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = appCardBorder(accent = true),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("nearby_selected_place_sheet")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = placeTypeLabel(place.type, strings),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = distanceLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("nearby_selected_place_close")
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (place.isFallbackReference) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("nearby_selected_fallback_badge_${place.id}")
                ) {
                    Text(
                        text = strings.nearbyFallbackBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (!place.sourceLabel.isNullOrBlank()) {
                Text(
                    text = place.sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("nearby_selected_source_label_${place.id}")
                )
            }

            if (!place.address.isNullOrBlank()) {
                Text(
                    text = "${strings.nearbyAddressLabel}: ${place.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onNavigate,
                    shape = RoundedCornerShape(14.dp),
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("nearby_marker_navigate_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.nearbyNavigateBtn, style = MaterialTheme.typography.labelLarge)
                }

                FilledTonalButton(
                    onClick = onViewOnMaps,
                    shape = RoundedCornerShape(14.dp),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("nearby_marker_view_maps_button")
                ) {
                    Icon(
                        imageVector = AppIcons.ExternalLink,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.nearbyViewOnMapsBtn, style = MaterialTheme.typography.labelMedium)
                }

                if (!place.phone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onCall(place.phone) },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("nearby_marker_call_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.nearbyCallBtn}: ${place.phone}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun placeBadgeColors(type: PlaceType): Pair<Color, Color> = when (type) {
    PlaceType.KRISHI_OFFICE ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    PlaceType.PESTICIDE, PlaceType.SEED, PlaceType.MARKET ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
}

private fun placeTypeLabel(type: PlaceType, strings: UiStrings): String = when (type) {
    PlaceType.PESTICIDE -> strings.nearbyFilterPesticide
    PlaceType.SEED -> strings.nearbyFilterSeed
    PlaceType.KRISHI_OFFICE -> strings.nearbyFilterKrishiOffice
    PlaceType.MARKET -> strings.nearbyFilterMarket
}

private fun externalMapsQueryForFilter(type: PlaceType?, locationLabel: String?): String {
    val base = when (type) {
        PlaceType.PESTICIDE -> "pesticide fertilizer agro shop"
        PlaceType.SEED -> "seed store agriculture"
        PlaceType.KRISHI_OFFICE -> "Upazila Agriculture Office DAE"
        PlaceType.MARKET -> "bazaar agriculture market"
        null -> "pesticide seed agriculture shop"
    }
    return listOfNotNull(base, locationLabel?.takeIf { it.isNotBlank() }).joinToString(" near ")
}

private fun dialPhone(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, "tel:$clean".toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
