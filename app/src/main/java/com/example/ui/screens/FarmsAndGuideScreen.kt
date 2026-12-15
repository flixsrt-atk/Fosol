package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FarmWeatherCacheEntity
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage
import com.example.data.model.HealthStatus
import com.example.data.model.ReminderStatus
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.ScanImageCodec
import com.example.data.units.AreaUnit
import com.example.data.units.LocalUnitSettings
import com.example.data.units.LocalUnitsConverter
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.AppEmptyOrErrorStateCard
import com.example.ui.components.BeforeAfterRecoveryCard
import com.example.ui.components.DiseaseGuideCard
import com.example.ui.components.HealthStatusBadge
import com.example.ui.components.NearbyPlaceRow
import com.example.ui.components.SkeletonScanList
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.cropIconFor
import com.example.ui.components.formatTimestamp
import com.example.ui.components.localizeDigits
import com.example.ui.components.openMapsCategorySearch
import com.example.ui.components.openMapsPin
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PlusJakartaFontFamily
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
import com.example.ui.theme.statusSevereColors
import com.example.ui.viewmodel.BeforeAfterUiState
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FarmsAndGuideScreen(
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean = true,
    farmsState: UiState<List<FarmRecord>>,
    onSaveFarm: (
        existingId: String?,
        name: String,
        location: String,
        primaryCrop: CropType,
        plotCount: Int,
        notes: String,
        onComplete: () -> Unit
    ) -> Unit,
    onDeleteFarm: (String) -> Unit,
    modifier: Modifier = Modifier,
    diseaseGuides: List<DiseaseGuideEntry> = AgronomyGuideCatalog.entries,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onScanCrop: (CropType) -> Unit = {},
    onOpenNearby: () -> Unit = {},
    scansState: UiState<List<ScanRecord>> = UiState.Success(emptyList()),
    beforeAfterState: BeforeAfterUiState = BeforeAfterUiState(),
    preselectedScanId: String? = null,
    onSyncBeforeAfter: (ScanRecord?, ScanRecord?) -> Unit = { _, _ -> },
    onSelectAfterPhotoUri: (ScanRecord, Uri) -> Unit = { _, _ -> },
    onRemoveAfterPhoto: (ScanRecord) -> Unit = {},
    onTakeFollowUpScan: (ScanRecord) -> Unit = {},
    onOpenFollowUpScan: (ScanRecord) -> Unit = {},
    onStartNewScan: () -> Unit = {},
    onReauthenticateClick: () -> Unit = {},
    allReminders: List<CareReminder> = emptyList(),
    onRetry: () -> Unit = {},
    comparisonScans: List<ScanRecord>? = null,
    hasMoreComparisonScans: Boolean = false,
    isLoadingMoreComparisonScans: Boolean = false,
    onLoadMoreComparisonScans: (() -> Unit)? = null,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    initialGuideEntryId: String? = null,
    activePlans: List<TreatmentPlan> = emptyList(),
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    farmWeatherCache: Map<String, FarmWeatherCacheEntity> = emptyMap(),
    onToggleFarmWeatherMute: ((FarmRecord, Boolean) -> Unit)? = null,
    onSaveFarmDetails: ((
        existingId: String?,
        name: String,
        location: String,
        primaryCrop: CropType,
        plotCount: Int,
        notes: String,
        growthStage: GrowthStage,
        areaValue: Double?,
        areaUnit: AreaUnit,
        plantingDateEpochMs: Long?,
        expectedHarvestDateEpochMs: Long?,
        onComplete: () -> Unit
    ) -> Unit)? = null
) {
    val allScans = (scansState as? UiState.Success)?.data.orEmpty()
    val effectiveComparisonScans = remember(comparisonScans, allScans) {
        if (!comparisonScans.isNullOrEmpty()) comparisonScans else allScans
    }
    var selectedSegment by rememberSaveable { mutableIntStateOf(0) } // 0 = Farms, 1 = Disease Guide
    var selectedBeforeAfterScanId by rememberSaveable {
        mutableStateOf(preselectedScanId ?: allScans.firstOrNull()?.id)
    }
    var showFarmDialog by remember { mutableStateOf(false) }
    var editingFarm by remember { mutableStateOf<FarmRecord?>(null) }
    var deleteCandidateFarm by remember { mutableStateOf<FarmRecord?>(null) }
    var guideSearchQuery by remember { mutableStateOf("") }
    var guideCropFilter by remember { mutableStateOf<CropType?>(null) }
    var expandedGuideId by remember(initialGuideEntryId) { mutableStateOf(initialGuideEntryId) }
    val guideListState = rememberLazyListState()

    LaunchedEffect(preselectedScanId) {
        if (!preselectedScanId.isNullOrBlank()) {
            selectedSegment = 0
            selectedBeforeAfterScanId = preselectedScanId
        }
    }

    LaunchedEffect(initialGuideEntryId, diseaseGuides) {
        val targetId = initialGuideEntryId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        selectedSegment = 1
        expandedGuideId = targetId
        guideCropFilter = null
        guideSearchQuery = ""
        val idx = diseaseGuides.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            guideListState.animateScrollToItem(idx + 3)
        }
    }

    LaunchedEffect(allScans, selectedBeforeAfterScanId, preselectedScanId) {
        if (allScans.isEmpty()) {
            selectedBeforeAfterScanId = null
        } else {
            val currentExists = selectedBeforeAfterScanId != null &&
                allScans.any { it.id == selectedBeforeAfterScanId }
            if (!currentExists) {
                selectedBeforeAfterScanId = preselectedScanId
                    ?.takeIf { target -> allScans.any { it.id == target } }
                    ?: allScans.firstOrNull()?.id
            }
        }
    }

    val filteredGuides = remember(diseaseGuides, guideCropFilter, guideSearchQuery) {
        val q = guideSearchQuery.trim().lowercase()
        diseaseGuides.filter { entry ->
            val matchesCrop = guideCropFilter == null || entry.cropType == guideCropFilter
            val matchesQuery = q.isEmpty() ||
                entry.titleBn.lowercase().contains(q) ||
                entry.titleEn.lowercase().contains(q) ||
                entry.cropLabelBn.lowercase().contains(q) ||
                entry.cropLabelEn.lowercase().contains(q) ||
                entry.subCropLabelBn.lowercase().contains(q) ||
                entry.subCropLabelEn.lowercase().contains(q) ||
                entry.symptomsBn.lowercase().contains(q) ||
                entry.symptomsEn.lowercase().contains(q) ||
                entry.scientificName.lowercase().contains(q) ||
                entry.keywords.any { it.lowercase().contains(q) }
            matchesCrop && matchesQuery
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Segmented Switch Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = standardTonalSurfaceColor(),
                    modifier = Modifier.widthIn(max = if (isExpanded) 520.dp else 720.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SegmentTabButton(
                            label = strings.tabMyFarms,
                            icon = AppIcons.Farms,
                            selected = selectedSegment == 0,
                            onClick = { selectedSegment = 0 },
                            tag = "segment_my_farms",
                            modifier = Modifier.weight(1f)
                        )
                        SegmentTabButton(
                            label = strings.tabDiseaseGuide,
                            icon = AppIcons.BookOpen,
                            selected = selectedSegment == 1,
                            onClick = { selectedSegment = 1 },
                            tag = "segment_disease_guide",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedSegment == 0) {
                val farmsListContent: @Composable (Modifier, Boolean) -> Unit = { listModifier, includeInlineSupporting ->
                    Box(
                        modifier = listModifier,
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                                .testTag("farms_list"),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                FarmsHeaderActionRow(
                                    farmsState = farmsState,
                                    strings = strings,
                                    language = language,
                                    onAddFarmClick = {
                                        editingFarm = null
                                        showFarmDialog = true
                                    }
                                )
                            }

                            when (farmsState) {
                                UiState.Loading -> item {
                                    SkeletonScanList(
                                        count = 3,
                                        modifier = Modifier.testTag("farms_loading_skeleton")
                                    )
                                }
                                is UiState.Error -> item {
                                    AppEmptyOrErrorStateCard(
                                        icon = AppIcons.AlertTriangle,
                                        message = farmsState.message,
                                        actionLabel = strings.retryButton,
                                        actionTag = "farms_retry_button",
                                        isError = true,
                                        onAction = onRetry,
                                        modifier = Modifier.testTag("farms_error_card")
                                    )
                                }
                                is UiState.Success -> {
                                    if (farmsState.data.isEmpty()) {
                                        item {
                                            Surface(
                                                shape = RoundedCornerShape(24.dp),
                                                color = standardTonalSurfaceColor(),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("farms_empty_card")
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(24.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(64.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = AppIcons.Farms,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(30.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = strings.farmEmptyTitle,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        textAlign = TextAlign.Center
                                                    )
                                                    Text(
                                                        text = strings.farmEmptySubtitle,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        items(farmsState.data, key = { it.id }) { farm ->
                                            val matchingScans = remember(allScans, farm.id, farm.name) {
                                                allScans.filter { scan ->
                                                    (scan.farmId != null && scan.farmId == farm.id) ||
                                                        (!scan.farmName.isNullOrBlank() &&
                                                            scan.farmName.equals(farm.name, ignoreCase = true))
                                                }
                                            }
                                            val openPlansCount = remember(allReminders, matchingScans, activePlans, farm.id) {
                                                val scanIds = matchingScans.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                                                val remCount = allReminders.count { rem ->
                                                    rem.statusEnum() != ReminderStatus.DONE &&
                                                        rem.scanId in scanIds
                                                }
                                                val planCount = activePlans.count { plan ->
                                                    plan.farmId == farm.id &&
                                                        plan.statusEnum() != TreatmentPlanStatus.COMPLETED
                                                }
                                                maxOf(planCount, remCount)
                                            }
                                            FarmCard(
                                                farm = farm,
                                                matchingScans = matchingScans,
                                                allScans = allScans,
                                                activePlans = activePlans,
                                                openPlansCount = openPlansCount,
                                                localUnitSettings = localUnitSettings,
                                                cachedWeather = farmWeatherCache[farm.id],
                                                strings = strings,
                                                language = language,
                                                onToggleWeatherMute = onToggleFarmWeatherMute?.let { cb ->
                                                    { muted -> cb(farm, muted) }
                                                },
                                                onEdit = {
                                                    editingFarm = farm
                                                    showFarmDialog = true
                                                },
                                                onDelete = { deleteCandidateFarm = farm }
                                            )
                                        }
                                    }
                                }
                            }

                            if (includeInlineSupporting) {
                                item {
                                    BeforeAfterComparisonSection(
                                        allScans = effectiveComparisonScans,
                                        selectedScanId = selectedBeforeAfterScanId,
                                        beforeAfterState = beforeAfterState,
                                        strings = strings,
                                        language = language,
                                        onSelectScan = { scan -> selectedBeforeAfterScanId = scan.id },
                                        onSyncBeforeAfter = onSyncBeforeAfter,
                                        onSelectAfterPhotoUri = onSelectAfterPhotoUri,
                                        onRemoveAfterPhoto = onRemoveAfterPhoto,
                                        onTakeFollowUpScan = onTakeFollowUpScan,
                                        onOpenFollowUpScan = onOpenFollowUpScan,
                                        onStartNewScan = onStartNewScan,
                                        onReauthenticateClick = onReauthenticateClick,
                                        allScansForFollowUp = allScans,
                                        externalPagination = onLoadMoreComparisonScans != null,
                                        hasMoreComparisonScans = hasMoreComparisonScans,
                                        isLoadingMoreComparisonScans = isLoadingMoreComparisonScans,
                                        onLoadMoreComparisonScans = onLoadMoreComparisonScans,
                                        onLoadFullPhoto = onLoadFullPhoto
                                    )
                                }

                                item {
                                    CachedNearbyAgroCard(
                                        cachedNearby = cachedNearbyAgro,
                                        strings = strings,
                                        language = language,
                                        onOpenNearby = onOpenNearby
                                    )
                                }
                            }
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        farmsListContent(
                            Modifier
                                .weight(0.48f)
                                .fillMaxHeight(),
                            false
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = elevatedTonalSurfaceColor(),
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight()
                                .padding(top = 6.dp, bottom = 14.dp, end = 20.dp)
                                .testTag("farms_supporting_pane")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = strings.farmsSupportingPaneTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    BeforeAfterComparisonSection(
                                        allScans = effectiveComparisonScans,
                                        selectedScanId = selectedBeforeAfterScanId,
                                        beforeAfterState = beforeAfterState,
                                        strings = strings,
                                        language = language,
                                        onSelectScan = { scan -> selectedBeforeAfterScanId = scan.id },
                                        onSyncBeforeAfter = onSyncBeforeAfter,
                                        onSelectAfterPhotoUri = onSelectAfterPhotoUri,
                                        onRemoveAfterPhoto = onRemoveAfterPhoto,
                                        onTakeFollowUpScan = onTakeFollowUpScan,
                                        onOpenFollowUpScan = onOpenFollowUpScan,
                                        onStartNewScan = onStartNewScan,
                                        onReauthenticateClick = onReauthenticateClick,
                                        allScansForFollowUp = allScans,
                                        externalPagination = onLoadMoreComparisonScans != null,
                                        hasMoreComparisonScans = hasMoreComparisonScans,
                                        isLoadingMoreComparisonScans = isLoadingMoreComparisonScans,
                                        onLoadMoreComparisonScans = onLoadMoreComparisonScans,
                                        onLoadFullPhoto = onLoadFullPhoto
                                    )
                                    CachedNearbyAgroCard(
                                        cachedNearby = cachedNearbyAgro,
                                        strings = strings,
                                        language = language,
                                        onOpenNearby = onOpenNearby
                                    )
                                }
                            }
                        }
                    }
                } else {
                    farmsListContent(Modifier.fillMaxSize(), true)
                }
            } else {
                val guideListContent: @Composable (Modifier) -> Unit = { listModifier ->
                    Box(
                        modifier = listModifier,
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = guideListState,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                                .testTag("guide_list"),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.guideSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = standardTonalSurfaceColor(),
                                        modifier = Modifier.testTag("guide_count_pill")
                                    ) {
                                        Text(
                                            text = localizeDigits(
                                                String.format(strings.guideCountFmt, filteredGuides.size),
                                                language
                                            ),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = PlusJakartaFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            item {
                                VoiceOutlinedTextField(
                                    value = guideSearchQuery,
                                    onValueChange = { guideSearchQuery = it },
                                    language = language,
                                    isOnline = isOnline,
                                    strings = strings,
                                    placeholderText = strings.guideSearchPlaceholder,
                                    leadingIcon = {
                                        Icon(imageVector = AppIcons.Search, contentDescription = null)
                                    },
                                    showClearButton = true,
                                    singleLine = true,
                                    maxLength = 100,
                                    shape = RoundedCornerShape(16.dp),
                                    testTagPrefix = "guide_search_input",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("guide_search_input")
                                )
                            }

                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        val allSelected = guideCropFilter == null
                                        FilterChip(
                                            selected = allSelected,
                                            onClick = { guideCropFilter = null },
                                            colors = appFilterChipColors(),
                                            border = appFilterChipBorder(allSelected),
                                            label = { Text(strings.guideFilterAllCrops) },
                                            modifier = Modifier.testTag("guide_filter_all")
                                        )
                                    }
                                    items(CropType.manualCropEntries) { crop ->
                                        val cropSelected = guideCropFilter == crop
                                        FilterChip(
                                            selected = cropSelected,
                                            onClick = {
                                                guideCropFilter = if (guideCropFilter == crop) null else crop
                                            },
                                            colors = appFilterChipColors(),
                                            border = appFilterChipBorder(cropSelected),
                                            label = { Text(crop.label(strings)) },
                                            modifier = Modifier.testTag("guide_filter_${crop.wireName.lowercase()}")
                                        )
                                    }
                                }
                            }

                            if (filteredGuides.isEmpty()) {
                                item {
                                    Surface(
                                        color = standardTonalSurfaceColor(),
                                        shape = RoundedCornerShape(22.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("guide_filter_empty_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Search,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                            Text(
                                                text = strings.guideNoMatches,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    guideCropFilter = null
                                                    guideSearchQuery = ""
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                colors = appTonalButtonColors(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("guide_clear_filters_button")
                                            ) {
                                                Text(
                                                    text = strings.guideClearFiltersBtn,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(filteredGuides, key = { it.id }) { entry ->
                                    val similarEntries = remember(entry.id, diseaseGuides) {
                                        diseaseGuides
                                            .filter {
                                                it.id != entry.id &&
                                                    (it.cropType == entry.cropType || it.visualProfile == entry.visualProfile)
                                            }
                                            .take(3)
                                    }
                                    DiseaseGuideCard(
                                        entry = entry,
                                        language = language,
                                        strings = strings,
                                        cachedNearbyAgro = cachedNearbyAgro,
                                        initialExpanded = expandedGuideId == entry.id,
                                        similarEntries = similarEntries,
                                        onSelectSimilarEntry = { sim ->
                                            expandedGuideId = sim.id
                                            if (guideCropFilter != null && guideCropFilter != sim.cropType) {
                                                guideCropFilter = null
                                            }
                                            if (guideSearchQuery.isNotBlank()) {
                                                guideSearchQuery = ""
                                            }
                                        },
                                        onScanCrop = { onScanCrop(entry.cropType) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        guideListContent(
                            Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = elevatedTonalSurfaceColor(),
                            modifier = Modifier
                                .weight(0.40f)
                                .fillMaxHeight()
                                .padding(top = 6.dp, bottom = 14.dp, end = 20.dp)
                                .testTag("guide_supporting_pane")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CachedNearbyAgroCard(
                                        cachedNearby = cachedNearbyAgro,
                                        strings = strings,
                                        language = language,
                                        onOpenNearby = onOpenNearby
                                    )
                                }
                            }
                        }
                    }
                } else {
                    guideListContent(Modifier.fillMaxSize())
                }
            }
        }
    }

    if (showFarmDialog) {
        FarmEditorDialog(
            existing = editingFarm,
            strings = strings,
            language = language,
            isOnline = isOnline,
            onDismiss = { showFarmDialog = false },
            onSave = { name, location, crop, plots, notes, stage, areaVal, areaUnit, plantMs, harvestMs ->
                if (onSaveFarmDetails != null) {
                    onSaveFarmDetails(
                        editingFarm?.id,
                        name,
                        location,
                        crop,
                        plots,
                        notes,
                        stage,
                        areaVal,
                        areaUnit,
                        plantMs,
                        harvestMs
                    ) {
                        showFarmDialog = false
                    }
                } else {
                    onSaveFarm(
                        editingFarm?.id,
                        name,
                        location,
                        crop,
                        plots,
                        notes
                    ) {
                        showFarmDialog = false
                    }
                }
            }
        )
    }

    val candidateDelete = deleteCandidateFarm
    if (candidateDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidateFarm = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("farm_delete_confirm_dialog"),
            title = {
                Text(
                    text = strings.farmDeleteConfirmTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = String.format(strings.farmDeleteConfirmBodyFmt, candidateDelete.name),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = candidateDelete.id
                        deleteCandidateFarm = null
                        onDeleteFarm(id)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("farm_confirm_delete_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidateFarm = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FarmsHeaderActionRow(
    farmsState: UiState<List<FarmRecord>>,
    strings: UiStrings,
    language: AppLanguage,
    onAddFarmClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = strings.tabMyFarms,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (farmsState is UiState.Success && farmsState.data.isNotEmpty()) {
                Text(
                    text = localizeDigits(
                        String.format(strings.farmCountFmt, farmsState.data.size),
                        language
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("farms_count_pill")
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Button(
            onClick = onAddFarmClick,
            shape = RoundedCornerShape(16.dp),
            colors = appPrimaryButtonColors(),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("add_farm_button")
        ) {
            Icon(
                imageVector = AppIcons.Plus,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.farmAddButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FarmCard(
    farm: FarmRecord,
    matchingScans: List<ScanRecord>,
    allScans: List<ScanRecord>,
    activePlans: List<TreatmentPlan>,
    openPlansCount: Int,
    localUnitSettings: LocalUnitSettings,
    cachedWeather: FarmWeatherCacheEntity?,
    strings: UiStrings,
    language: AppLanguage,
    onToggleWeatherMute: ((Boolean) -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val latestScan = matchingScans.firstOrNull()
    val severeCount = remember(matchingScans) {
        matchingScans.count { it.statusEnum() == HealthStatus.SEVERE }
    }
    val mildCount = remember(matchingScans) {
        matchingScans.count { it.statusEnum() == HealthStatus.MILD }
    }
    val productsCatalog = remember(context) { ApprovedProductCatalog.loadProducts(context) }
    val phiConflict = remember(farm, activePlans, allScans, productsCatalog) {
        RecoveryTimelineAnalyzer.findPreHarvestConflict(farm, activePlans, allScans, productsCatalog)
    }
    val weatherReport = remember(cachedWeather) { cachedWeather?.toWeatherReport() }
    val stage = farm.growthStageEnum()
    val areaText = remember(farm.areaValue, farm.areaUnit, localUnitSettings, language) {
        farm.areaValue?.takeIf { it > 0.0 }?.let { raw ->
            LocalUnitsConverter.formatArea(
                value = raw,
                storedUnit = farm.areaUnitEnum(),
                displaySettings = localUnitSettings,
                language = language
            )
        }
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("farm_card_${farm.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = cropIconFor(farm.cropEnum()),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = farm.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val metaSub = buildList {
                            add("${farm.cropEnum().label(strings)} • ${farm.plotCount} ${strings.farmPlotsUnit}")
                            if (areaText != null) add(areaText)
                            if (stage != GrowthStage.UNKNOWN) add(stage.label(strings))
                        }.joinToString(" • ")
                        Text(
                            text = localizeDigits(metaSub, language),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaFontFamily
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("farm_edit_${farm.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = strings.farmDialogEditTitle
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("farm_delete_${farm.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.Trash,
                            contentDescription = strings.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (farm.location.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.MapPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = farm.location,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (farm.notes.isNotBlank()) {
                Text(
                    text = farm.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Connected Farm Scan Health Summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("farm_scans_badge_${farm.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (matchingScans.isEmpty()) {
                                strings.farmNoScansYet
                            } else {
                                localizeDigits(
                                    String.format(strings.farmScanCountFmt, matchingScans.size),
                                    language
                                )
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (latestScan != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            HealthStatusBadge(
                                status = latestScan.statusEnum(),
                                strings = strings
                            )
                        }
                    }

                    if (matchingScans.isNotEmpty() || openPlansCount > 0) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (openPlansCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .semantics(mergeDescendants = true) {}
                                        .testTag("farm_open_plans_${farm.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Bell,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = localizeDigits(
                                                String.format(strings.farmOpenPlansFmt, openPlansCount),
                                                language
                                            ),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = PlusJakartaFontFamily
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            if (matchingScans.isNotEmpty()) {
                                val healthyColors = statusHealthyColors()
                                val mildColors = statusMildColors()
                                val severeColors = statusSevereColors()
                                val (riskLabel, riskIcon, riskPalette) = when {
                                    severeCount > 0 || latestScan?.statusEnum() == HealthStatus.SEVERE ->
                                        Triple(strings.farmRiskHigh, AppIcons.AlertTriangle, severeColors)
                                    mildCount > 0 || openPlansCount > 0 || latestScan?.statusEnum() == HealthStatus.MILD ->
                                        Triple(strings.farmRiskMedium, AppIcons.Info, mildColors)
                                    else ->
                                        Triple(strings.farmRiskLow, AppIcons.ShieldCheck, healthyColors)
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = riskPalette.container,
                                    modifier = Modifier
                                        .semantics(mergeDescendants = true) {}
                                        .testTag("farm_risk_chip_${farm.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = riskIcon,
                                            contentDescription = riskLabel,
                                            tint = riskPalette.content,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = riskLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = riskPalette.content
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (phiConflict != null) {
                val severe = statusSevereColors()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = severe.container,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("farm_phi_conflict_${farm.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.AlertTriangle,
                            contentDescription = null,
                            tint = severe.content,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = localizeDigits(
                                String.format(
                                    strings.farmPreHarvestConflictFmt,
                                    phiConflict.daysUntilHarvest,
                                    phiConflict.maxPreHarvestDays
                                ),
                                language
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = severe.content
                        )
                    }
                }
            }

            if (weatherReport != null || onToggleWeatherMute != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (weatherReport != null) {
                                val riskColors = when (weatherReport.riskLevel) {
                                    WeatherRiskLevel.LOW -> statusHealthyColors()
                                    WeatherRiskLevel.MODERATE -> statusMildColors()
                                    WeatherRiskLevel.HIGH -> statusSevereColors()
                                }
                                val riskWord = when (weatherReport.riskLevel) {
                                    WeatherRiskLevel.LOW -> strings.weatherRiskLevelLow
                                    WeatherRiskLevel.MODERATE -> strings.weatherRiskLevelModerate
                                    WeatherRiskLevel.HIGH -> strings.weatherRiskLevelHigh
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = riskColors.container
                                ) {
                                    Text(
                                        text = localizeDigits(
                                            String.format(
                                                strings.weatherChipLiveFmt,
                                                WeatherRepository.formatRoundedTemp(weatherReport.temperatureC),
                                                riskWord
                                            ),
                                            language
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = riskColors.content,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = strings.weatherAlertsMuteLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (onToggleWeatherMute != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (farm.weatherAlertsMuted) {
                                            strings.weatherAlertsMutedBadge
                                        } else {
                                            strings.weatherAlertsMuteLabel
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = !farm.weatherAlertsMuted,
                                        onCheckedChange = { alertsOn -> onToggleWeatherMute(!alertsOn) },
                                        modifier = Modifier.testTag("farm_weather_mute_switch_${farm.id}")
                                    )
                                }
                            }
                        }
                        if (weatherReport != null) {
                            Text(
                                text = strings.weatherAttributionText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FarmEditorDialog(
    existing: FarmRecord?,
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        CropType,
        Int,
        String,
        GrowthStage,
        Double?,
        AreaUnit,
        Long?,
        Long?
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var location by remember { mutableStateOf(existing?.location.orEmpty()) }
    var primaryCrop by remember {
        mutableStateOf(
            existing?.cropEnum()?.takeIf { it in CropType.farmCropEntries } ?: CropType.RICE
        )
    }
    var plotCountText by remember { mutableStateOf((existing?.plotCount ?: 1L).toString()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var growthStage by remember { mutableStateOf(existing?.growthStageEnum() ?: GrowthStage.UNKNOWN) }
    var areaText by remember {
        mutableStateOf(existing?.areaValue?.let { LocalUnitsConverter.formatCompactDecimal(it) }.orEmpty())
    }
    var areaUnit by remember { mutableStateOf(existing?.areaUnitEnum() ?: AreaUnit.SHOTOK) }
    var plantingDateEpochMs by remember { mutableStateOf(existing?.plantingDateEpochMs) }
    var expectedHarvestDateEpochMs by remember { mutableStateOf(existing?.expectedHarvestDateEpochMs) }
    var activeDatePickerTarget by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) strings.farmDialogAddTitle else strings.farmDialogEditTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            VoiceOutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(80)
                    validationError = null
                },
                language = language,
                isOnline = isOnline,
                strings = strings,
                labelText = strings.farmNameLabel,
                placeholderText = strings.farmNameHint,
                singleLine = true,
                maxLength = 80,
                testTagPrefix = "farm_name_input",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_name_input")
            )
            VoiceOutlinedTextField(
                value = location,
                onValueChange = { location = it.take(100) },
                language = language,
                isOnline = isOnline,
                strings = strings,
                labelText = strings.farmLocationLabel,
                placeholderText = strings.farmLocationHint,
                singleLine = true,
                maxLength = 100,
                testTagPrefix = "farm_location_input",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_location_input")
            )
            Text(
                text = strings.farmCropLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CropType.farmCropEntries.forEach { crop ->
                    val selected = primaryCrop == crop
                    FilterChip(
                        selected = selected,
                        onClick = { primaryCrop = crop },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(selected),
                        label = { Text(crop.label(strings)) }
                    )
                }
            }
            OutlinedTextField(
                value = plotCountText,
                onValueChange = { raw ->
                    plotCountText = raw.filter { it.isDigit() }.take(3)
                },
                label = { Text(strings.farmPlotsLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_plots_input")
            )
            Text(
                text = strings.farmGrowthStageLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GrowthStage.entries.forEach { st ->
                    val selected = growthStage == st
                    FilterChip(
                        selected = selected,
                        onClick = { growthStage = st },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(selected),
                        label = { Text(st.label(strings)) },
                        modifier = Modifier.testTag("farm_stage_${st.wireName.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = areaText,
                onValueChange = { raw ->
                    areaText = raw.filter { it.isDigit() || it == '.' }.take(10)
                },
                label = { Text(strings.farmAreaLabel) },
                placeholder = { Text(strings.farmAreaValueHint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_area_input")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AreaUnit.entries.forEach { unit ->
                    val selected = areaUnit == unit
                    FilterChip(
                        selected = selected,
                        onClick = { areaUnit = unit },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(selected),
                        label = { Text(unit.label(language)) },
                        modifier = Modifier.testTag("farm_area_unit_${unit.wireName}")
                    )
                }
            }

            val dateFormatter = remember(language) {
                val loc = if (language == AppLanguage.BANGLA) Locale("bn", "BD") else Locale.US
                SimpleDateFormat("d MMM yyyy", loc)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { activeDatePickerTarget = "planting" },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("farm_planting_date_btn")
                ) {
                    Text(
                        text = plantingDateEpochMs?.let {
                            "${strings.farmPlantingDateLabel}: ${dateFormatter.format(Date(it))}"
                        } ?: strings.farmPlantingDateLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (plantingDateEpochMs != null) {
                    TextButton(
                        onClick = { plantingDateEpochMs = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.farmClearDateBtn)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { activeDatePickerTarget = "harvest" },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("farm_harvest_date_btn")
                ) {
                    Text(
                        text = expectedHarvestDateEpochMs?.let {
                            "${strings.farmHarvestDateLabel}: ${dateFormatter.format(Date(it))}"
                        } ?: strings.farmHarvestDateLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (expectedHarvestDateEpochMs != null) {
                    TextButton(
                        onClick = { expectedHarvestDateEpochMs = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.farmClearDateBtn)
                    }
                }
            }

            VoiceOutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                language = language,
                isOnline = isOnline,
                strings = strings,
                labelText = strings.farmNotesLabel,
                singleLine = false,
                maxLines = 3,
                maxLength = 300,
                testTagPrefix = "farm_notes_input",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_notes_input")
            )
            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            validationError = strings.farmNameRequiredError
                        } else {
                            val plots = (plotCountText.toIntOrNull() ?: 1).coerceIn(1, 100)
                            val parsedArea = areaText.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100_000.0 }
                            onSave(
                                trimmed,
                                location.trim(),
                                primaryCrop,
                                plots,
                                notes.trim(),
                                growthStage,
                                parsedArea,
                                areaUnit,
                                plantingDateEpochMs,
                                expectedHarvestDateEpochMs
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("farm_save_button")
                ) {
                    Text(strings.farmSaveButton)
                }
            }
        }
    }

    val pickerTarget = activeDatePickerTarget
    if (pickerTarget != null) {
        val initialMs = if (pickerTarget == "planting") {
            plantingDateEpochMs ?: System.currentTimeMillis()
        } else {
            expectedHarvestDateEpochMs ?: (System.currentTimeMillis() + 30L * 86_400_000L)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
        DatePickerDialog(
            onDismissRequest = { activeDatePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            if (pickerTarget == "planting") {
                                plantingDateEpochMs = picked
                            } else {
                                expectedHarvestDateEpochMs = picked
                            }
                        }
                        activeDatePickerTarget = null
                    }
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerTarget = null }) {
                    Text(strings.cancel)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CachedNearbyAgroCard(
    cachedNearby: NearbyAgroCacheEntity?,
    strings: UiStrings,
    language: AppLanguage,
    onOpenNearby: () -> Unit = {}
) {
    val context = LocalContext.current
    val places = remember(cachedNearby) { cachedNearby?.placesList().orEmpty() }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cached_nearby_agro_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Store,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyCachedOfflineTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (cachedNearby != null) {
                        val timeText = formatTimestamp(Date(cachedNearby.cachedAtEpochMs), language)
                        Text(
                            text = buildString {
                                cachedNearby.locationLabel?.takeIf { it.isNotBlank() }?.let {
                                    append(it)
                                    append(" • ")
                                }
                                append(String.format(strings.nearbyCachedAtFmt, timeText))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (places.isNotEmpty()) {
                places.forEach { raw ->
                    NearbyPlaceRow(
                        raw = raw,
                        icon = AppIcons.Store,
                        tint = MaterialTheme.colorScheme.primary,
                        openInMapsLabel = strings.openInMapsLabel,
                        onOpenMaps = { place ->
                            openMapsPin(context, place.displayText, place.latitude, place.longitude)
                        }
                    )
                }
            } else {
                Text(
                    text = strings.nearbyCachedEmptyDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (cachedNearby != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val areaQuery = listOfNotNull(
                                "pesticide fertilizer agriculture shop",
                                cachedNearby.locationLabel?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(context, areaQuery, cachedNearby.latitude, cachedNearby.longitude)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.nearbyFindAgroMapsBtn, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val daeQuery = listOfNotNull(
                                "Upazila Agriculture Office DAE",
                                cachedNearby.locationLabel?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(context, daeQuery, cachedNearby.latitude, cachedNearby.longitude)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AgroOffice,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.nearbyFindDaeMapsBtn, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            FilledTonalButton(
                onClick = onOpenNearby,
                shape = RoundedCornerShape(14.dp),
                colors = appTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("farms_open_nearby_button")
            ) {
                Icon(
                    imageVector = AppIcons.Map,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.nearbyViewAllMapBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterComparisonSection(
    allScans: List<ScanRecord>,
    selectedScanId: String?,
    beforeAfterState: BeforeAfterUiState,
    strings: UiStrings,
    language: AppLanguage,
    onSelectScan: (ScanRecord) -> Unit,
    onSyncBeforeAfter: (ScanRecord?, ScanRecord?) -> Unit,
    onSelectAfterPhotoUri: (ScanRecord, Uri) -> Unit,
    onRemoveAfterPhoto: (ScanRecord) -> Unit,
    onTakeFollowUpScan: (ScanRecord) -> Unit,
    onOpenFollowUpScan: (ScanRecord) -> Unit,
    onStartNewScan: () -> Unit,
    onReauthenticateClick: () -> Unit,
    allScansForFollowUp: List<ScanRecord> = allScans,
    externalPagination: Boolean = false,
    hasMoreComparisonScans: Boolean = false,
    isLoadingMoreComparisonScans: Boolean = false,
    onLoadMoreComparisonScans: (() -> Unit)? = null,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null
) {
    if (allScans.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = standardTonalSurfaceColor(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("farms_before_after_empty")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Compare,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.beforeAfterTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = strings.beforeAfterEmptyHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onStartNewScan,
                    shape = RoundedCornerShape(14.dp),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("farms_before_after_scan_cta")
                ) {
                    Icon(
                        imageVector = AppIcons.Camera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.beforeAfterEmptyCta,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        return
    }

    var localStripLimit by rememberSaveable { mutableIntStateOf(20) }
    val stripScans = remember(allScans, externalPagination, localStripLimit) {
        if (externalPagination) allScans else allScans.take(localStripLimit)
    }
    val canLoadMore = if (externalPagination) {
        hasMoreComparisonScans && onLoadMoreComparisonScans != null
    } else {
        allScans.size > localStripLimit
    }

    val lookupPool = remember(allScans, allScansForFollowUp) {
        (allScans + allScansForFollowUp).distinctBy { it.id.ifBlank { it.hashCode().toString() } }
    }
    val selectedScan = lookupPool.firstOrNull { it.id == selectedScanId } ?: stripScans.first()
    val resolvedFollowUp = remember(selectedScan, lookupPool) {
        selectedScan.lastFollowUpScanId?.let { fId ->
            lookupPool.firstOrNull { it.id == fId }
        } ?: lookupPool.firstOrNull {
            selectedScan.id.isNotBlank() && it.parentScanId == selectedScan.id
        }
    }
    val timelineScans = remember(selectedScan, lookupPool) {
        val rootId = selectedScan.parentScanId?.takeIf { it.isNotBlank() } ?: selectedScan.id
        if (rootId.isBlank()) {
            listOf(selectedScan)
        } else {
            lookupPool
                .filter { it.id == rootId || it.parentScanId == rootId }
                .distinctBy { it.id }
                .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    LaunchedEffect(selectedScan.id, resolvedFollowUp?.id) {
        onSyncBeforeAfter(selectedScan, resolvedFollowUp)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("before_after_farms_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Compare,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.beforeAfterTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = strings.beforeAfterPickScanHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("farms_before_after_scan_strip")
        ) {
            items(stripScans, key = { it.id.ifBlank { it.hashCode().toString() } }) { scan ->
                val isSelected = scan.id == selectedScan.id
                BeforeAfterScanSelectorChip(
                    scan = scan,
                    selected = isSelected,
                    language = language,
                    onClick = { onSelectScan(scan) }
                )
            }
            if (isLoadingMoreComparisonScans) {
                item(key = "farms_strip_loading") {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("farms_strip_loading_indicator"),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
            } else if (canLoadMore) {
                item(key = "farms_strip_load_more") {
                    FilledTonalButton(
                        onClick = {
                            if (externalPagination) {
                                onLoadMoreComparisonScans?.invoke()
                            } else {
                                localStripLimit += 20
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = appTonalButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 58.dp)
                            .testTag("farms_strip_load_more_button")
                    ) {
                        Text(
                            text = strings.loadMoreScansBtn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        BeforeAfterRecoveryCard(
            scan = selectedScan,
            followUpScan = resolvedFollowUp,
            beforeAfterState = beforeAfterState,
            strings = strings,
            onSelectAfterPhotoUri = { uri -> onSelectAfterPhotoUri(selectedScan, uri) },
            onRemoveAfterPhoto = { onRemoveAfterPhoto(selectedScan) },
            onTakeFollowUpScan = { onTakeFollowUpScan(selectedScan) },
            onOpenFollowUpScan = onOpenFollowUpScan,
            onReauthenticateClick = onReauthenticateClick,
            timelineScans = timelineScans,
            onOpenTimelineScan = onOpenFollowUpScan,
            language = language,
            onLoadFullPhoto = onLoadFullPhoto
        )
    }
}

@Composable
private fun BeforeAfterScanSelectorChip(
    scan: ScanRecord,
    selected: Boolean,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val thumbRaw = scan.effectiveThumbBase64()
    val thumbBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(thumbRaw),
        key1 = thumbRaw
    ) {
        if (value == null && !thumbRaw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(thumbRaw)
        }
    }
    val dateText = remember(scan.createdAt, language) {
        formatTimestamp(scan.createdAt?.toDate(), language)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (selected) {
            BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary)
        } else {
            appCardBorder()
        },
        modifier = Modifier
            .widthIn(min = 176.dp, max = 236.dp)
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .testTag("farms_before_after_scan_${scan.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val thumb = thumbBitmap
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = scan.cropDisplayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = cropIconFor(scan.cropEnum()),
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${scan.cropDisplayName} • ${scan.diseaseName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (dateText.isNotBlank()) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
