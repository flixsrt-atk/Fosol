package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.AnalyticsEvents
import com.example.data.location.NearbyLocatorService
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.FreeInteractiveMap
import com.example.ui.components.localizeDigits
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PlusJakartaFontFamily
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
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.viewmodel.NearbyPlacesUiState

enum class NearbyViewMode {
    MAP,
    LIST
}

@OptIn(ExperimentalLayoutApi::class)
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
    autoRequestPermissionOnOpen: Boolean = true
) {
    val context = LocalContext.current
    var viewMode by rememberSaveable { mutableStateOf(initialViewMode) }
    var hasAutoPromptedPermission by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionResult()
    }

    LaunchedEffect(uiState.hasLocationPermission, autoRequestPermissionOnOpen) {
        if (autoRequestPermissionOnOpen && !uiState.hasLocationPermission && !hasAutoPromptedPermission) {
            hasAutoPromptedPermission = true
            runCatching {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("nearby_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isExpanded = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .widthIn(max = if (isExpanded) 1240.dp else 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header Row: Close + Title + Map/List Toggle (compact) + Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        imageVector = AppIcons.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyScreenTitle,
                        style = MaterialTheme.typography.titleLarge,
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
                        fontFamily = PlusJakartaFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // [Map] / [List] Toggle on compact/medium screens; expanded shows both side-by-side
                if (!isExpanded) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = standardTonalSurfaceColor()
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ViewModeChip(
                                label = strings.nearbyViewMapTab,
                                icon = AppIcons.Map,
                                selected = viewMode == NearbyViewMode.MAP,
                                onClick = { viewMode = NearbyViewMode.MAP },
                                tag = "nearby_view_map_tab"
                            )
                            ViewModeChip(
                                label = strings.nearbyViewListTab,
                                icon = AppIcons.ListView,
                                selected = viewMode == NearbyViewMode.LIST,
                                onClick = { viewMode = NearbyViewMode.LIST },
                                tag = "nearby_view_list_tab"
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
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

            // Location Permission Card (borderless tonal container; filled CTA)
            if (!uiState.hasLocationPermission) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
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
                            onClick = {
                                runCatching {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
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

            // Compact borderless status banners
            if (uiState.isApproximateLocation) {
                NearbyStatusBanner(
                    icon = AppIcons.AlertTriangle,
                    text = strings.nearbyApproxLocationBanner,
                    containerColor = statusMildColors().container,
                    contentColor = statusMildColors().content,
                    tag = "nearby_approximate_banner"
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
                    containerColor = statusMildColors().container,
                    contentColor = statusMildColors().content,
                    tag = "nearby_fallback_directory_banner"
                )
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Category Filter Chips (minimum 48dp touch height)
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

            // Distance Radius Selector (localized digits + PlusJakartaFontFamily)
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
                                text = kmText,
                                fontFamily = PlusJakartaFontFamily
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("nearby_radius_$km")
                    )
                }
            }

            // Main Content: Expanded Side-by-Side Map + List OR Compact Switched View
            if (isExpanded) {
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
                                        fontFamily = PlusJakartaFontFamily,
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
                                    NearbyLocatorService.launchMapsIntent(context, primary, fallback)
                                },
                                onNavigatePlace = { place ->
                                    val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(place)
                                    NearbyLocatorService.launchMapsIntent(context, primary, fallback)
                                },
                                onCallPhone = { place, phone ->
                                    if (place.type == PlaceType.KRISHI_OFFICE) {
                                        AnalyticsEvents.logCallOfficerClicked()
                                    }
                                    dialPhone(context, phone)
                                },
                                onResetFilters = resetFiltersAndWiden,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (viewMode == NearbyViewMode.MAP) {
                        NearbyMapContent(
                            uiState = uiState,
                            strings = strings,
                            language = language,
                            onSelectPlace = onSelectPlace,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        NearbyListContent(
                            uiState = uiState,
                            strings = strings,
                            language = language,
                            onSelectPlace = { place ->
                                onSelectPlace(place)
                                viewMode = NearbyViewMode.MAP
                            },
                            onViewOnMaps = { place ->
                                val (primary, fallback) = NearbyLocatorService.buildMapsPlaceIntent(place)
                                NearbyLocatorService.launchMapsIntent(context, primary, fallback)
                            },
                            onNavigatePlace = { place ->
                                val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(place)
                                NearbyLocatorService.launchMapsIntent(context, primary, fallback)
                            },
                            onCallPhone = { place, phone ->
                                if (place.type == PlaceType.KRISHI_OFFICE) {
                                    AnalyticsEvents.logCallOfficerClicked()
                                }
                                dialPhone(context, phone)
                            },
                            onResetFilters = resetFiltersAndWiden,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Persistent External Google Maps Fallback / Launch CTA
            val openGoogleMapsClick = {
                val query = externalMapsQueryForFilter(uiState.selectedTypeFilter, uiState.locationLabel)
                val (primary, fallback) = NearbyLocatorService.buildMapsQueryIntent(
                    query = query,
                    lat = uiState.userLatitude,
                    lon = uiState.userLongitude
                )
                NearbyLocatorService.launchMapsIntent(context, primary, fallback)
            }
            val useFilledBottomCta = !isExpanded && viewMode == NearbyViewMode.MAP && uiState.selectedPlace == null
            if (useFilledBottomCta) {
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

@Composable
private fun NearbyStatusBanner(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    iconTint: Color = contentColor
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NearbyMapContent(
    uiState: NearbyPlacesUiState,
    strings: UiStrings,
    language: AppLanguage,
    onSelectPlace: (NearbyPlace?) -> Unit,
    modifier: Modifier = Modifier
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
            modifier = Modifier.fillMaxSize()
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
                    NearbyLocatorService.launchMapsIntent(context, primary, fallback)
                },
                onNavigate = {
                    val (primary, fallback) = NearbyLocatorService.buildMapsNavigateIntent(selectedPlace)
                    NearbyLocatorService.launchMapsIntent(context, primary, fallback)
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
    modifier: Modifier = Modifier
) {
    if (uiState.filteredPlaces.isEmpty() && !uiState.isLoading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = elevatedTonalSurfaceColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nearby_empty_filter_state")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.MapPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = strings.nearbyEmptyFilterTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.nearbyEmptyFilterDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    FilledTonalButton(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(14.dp),
                        colors = appTonalButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("nearby_clear_filters_button")
                    ) {
                        Text(
                            text = localizeDigits(strings.nearbyResetFiltersBtn, language),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = PlusJakartaFontFamily
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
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
                    fontFamily = PlusJakartaFontFamily,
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
                Button(
                    onClick = onNavigate,
                    shape = RoundedCornerShape(12.dp),
                    colors = appPrimaryButtonColors(),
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
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = PlusJakartaFontFamily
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
                        fontFamily = PlusJakartaFontFamily,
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
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = PlusJakartaFontFamily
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
private fun placeBadgeColors(type: PlaceType): Pair<Color, Color> {
    val healthy = statusHealthyColors()
    val mild = statusMildColors()
    return when (type) {
        PlaceType.PESTICIDE -> healthy.container to healthy.content
        PlaceType.KRISHI_OFFICE ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        PlaceType.SEED, PlaceType.MARKET -> mild.container to mild.content
    }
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
