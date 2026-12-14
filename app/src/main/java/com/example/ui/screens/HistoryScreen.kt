package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import android.graphics.Bitmap
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.CareReminder
import com.example.data.model.FeedbackReason
import com.example.data.model.HealthStatus
import com.example.data.model.NearbyPlace
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.units.LocalUnitSettings
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.AppEmptyOrErrorStateCard
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.SkeletonScanList
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.localizeDigits
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState

private enum class HistoryFilter {
    ALL,
    HEALTHY,
    MILD,
    SEVERE,
    WITH_REMINDERS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    scansState: UiState<List<ScanRecord>>,
    selectedScan: ScanRecord?,
    followUpState: FollowUpUiState,
    onSelectScan: (ScanRecord?) -> Unit,
    onDeleteScan: (String) -> Unit,
    onAskFollowUp: (ScanRecord, String) -> Unit,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    isTranslating: Boolean = false,
    onMarkTreatmentStarted: (ScanRecord) -> Unit = {},
    onScheduleReminder: (ScanRecord, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    allReminders: List<CareReminder> = emptyList(),
    onUpdateReminder: (String, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onOpenReminderHub: () -> Unit = {},
    onOpenNearby: () -> Unit = {},
    onReauthenticateClick: () -> Unit = {},
    onSubmitFeedback: (ScanRecord, Boolean, FeedbackReason?) -> Unit = { _, _, _ -> },
    onRetry: () -> Unit = {},
    checkedActionStepsForScan: (String) -> Set<Int> = { emptySet() },
    onToggleActionStepDone: ((ScanRecord, Int) -> Unit)? = null,
    paginatedScans: List<ScanRecord>? = null,
    hasMoreScans: Boolean = false,
    isLoadingMoreScans: Boolean = false,
    searchResults: List<ScanRecord>? = null,
    onLoadMoreScans: (() -> Unit)? = null,
    onFilterChange: ((HealthStatus?) -> Unit)? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    activePlansByScanId: Map<String, TreatmentPlan> = emptyMap(),
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    nearestOfficeWithPhone: NearbyPlace? = null,
    onStartTreatmentPlan: ((ScanRecord) -> Unit)? = null,
    onTogglePlanStep: ((String, String) -> Unit)? = null,
    onUpdatePlanCheckpoints: ((String, List<Int>, ScanRecord) -> Unit)? = null,
    onTakeFollowUpPhoto: ((ScanRecord) -> Unit)? = null,
    onOpenInGuide: ((String) -> Unit)? = null,
    onSubmitStructuredFeedback: ((ScanRecord, String, String?, String?, Boolean, FeedbackReason?) -> Unit)? = null
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var deleteCandidateId by remember { mutableStateOf<String?>(null) }
    var reminderTargetPair by remember { mutableStateOf<Pair<ScanRecord, CareReminder?>?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedFilter) {
        val status = when (selectedFilter) {
            HistoryFilter.HEALTHY -> HealthStatus.HEALTHY
            HistoryFilter.MILD -> HealthStatus.MILD
            HistoryFilter.SEVERE -> HealthStatus.SEVERE
            HistoryFilter.ALL, HistoryFilter.WITH_REMINDERS -> null
        }
        onFilterChange?.invoke(status)
    }

    LaunchedEffect(searchQuery) {
        onSearchQueryChange?.invoke(searchQuery)
    }

    LaunchedEffect(listState, hasMoreScans, isLoadingMoreScans, searchQuery, selectedFilter) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, totalCount) ->
            if (totalCount > 0 &&
                lastVisible >= totalCount - 5 &&
                hasMoreScans &&
                !isLoadingMoreScans &&
                searchQuery.isBlank() &&
                selectedFilter != HistoryFilter.WITH_REMINDERS
            ) {
                onLoadMoreScans?.invoke()
            }
        }
    }

    val enabledReminderCount = remember(allReminders, activeRemindersByScanId) {
        if (allReminders.isNotEmpty()) {
            allReminders.count {
                val st = it.statusEnum()
                st == ReminderStatus.PENDING || st == ReminderStatus.SNOOZED
            }
        } else {
            activeRemindersByScanId.size
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (selectedScan != null) {
            BackHandler { onSelectScan(null) }
        }

        val listPaneContent: @Composable (Modifier) -> Unit = { paneModifier ->
            Box(
                modifier = paneModifier,
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                        .testTag("history_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.historyTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                val liveOrPagedScans = when {
                                    searchQuery.isNotBlank() && searchResults != null -> searchResults
                                    paginatedScans != null -> paginatedScans
                                    scansState is UiState.Success -> scansState.data
                                    else -> emptyList()
                                }
                                if (scansState is UiState.Success && (scansState.data.isNotEmpty() || liveOrPagedScans.isNotEmpty())) {
                                    val filteredCount = filterScans(
                                        scans = liveOrPagedScans,
                                        filter = selectedFilter,
                                        query = searchQuery,
                                        activeRemindersByScanId = activeRemindersByScanId
                                    ).size
                                    Text(
                                        text = localizeDigits(
                                            String.format(strings.historyCountFmt, filteredCount),
                                            language
                                        ),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = PlusJakartaFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("history_count_pill")
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenReminderHub,
                                shape = RoundedCornerShape(50),
                                colors = appTonalButtonColors(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_open_reminder_hub_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.Bell,
                                    contentDescription = strings.reminderHubIconDesc,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (enabledReminderCount > 0) {
                                        localizeDigits(
                                            "${strings.historyFilterReminders} ($enabledReminderCount)",
                                            language
                                        )
                                    } else {
                                        strings.historyFilterReminders
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    val hasAnyScansForSearch = (scansState is UiState.Success && scansState.data.isNotEmpty()) ||
                        !paginatedScans.isNullOrEmpty() ||
                        searchQuery.isNotEmpty()
                    if (hasAnyScansForSearch) {
                        item {
                            VoiceOutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                language = language,
                                isOnline = isOnline,
                                strings = strings,
                                placeholderText = strings.historySearchHint,
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                singleLine = true,
                                maxLength = 80,
                                showClearButton = true,
                                shape = RoundedCornerShape(16.dp),
                                testTagPrefix = "history_search",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_search_input")
                            )
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                val allSelected = selectedFilter == HistoryFilter.ALL
                                FilterChip(
                                    selected = allSelected,
                                    onClick = { selectedFilter = HistoryFilter.ALL },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(allSelected),
                                    label = {
                                        Text(
                                            text = strings.historyFilterAll,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    modifier = Modifier.testTag("history_filter_all")
                                )
                            }
                            items(HealthStatus.entries) { status ->
                                val targetFilter = when (status) {
                                    HealthStatus.HEALTHY -> HistoryFilter.HEALTHY
                                    HealthStatus.MILD -> HistoryFilter.MILD
                                    HealthStatus.SEVERE -> HistoryFilter.SEVERE
                                }
                                val statusSelected = selectedFilter == targetFilter
                                FilterChip(
                                    selected = statusSelected,
                                    onClick = { selectedFilter = targetFilter },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(statusSelected),
                                    label = {
                                        Text(
                                            text = status.label(strings),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    modifier = Modifier.testTag("history_filter_${status.wireName.lowercase()}")
                                )
                            }
                            item {
                                val remindersSelected = selectedFilter == HistoryFilter.WITH_REMINDERS
                                FilterChip(
                                    selected = remindersSelected,
                                    onClick = { selectedFilter = HistoryFilter.WITH_REMINDERS },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(remindersSelected),
                                    label = {
                                        Text(
                                            text = strings.historyFilterReminders,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    modifier = Modifier.testTag("history_filter_reminders")
                                )
                            }
                        }
                    }

                    when (scansState) {
                        UiState.Loading -> item {
                            SkeletonScanList(
                                count = 4,
                                modifier = Modifier.testTag("history_loading_skeleton")
                            )
                        }
                        is UiState.Error -> item {
                            AppEmptyOrErrorStateCard(
                                icon = AppIcons.AlertTriangle,
                                message = scansState.message,
                                actionLabel = strings.retryButton,
                                actionTag = "history_retry_button",
                                isError = true,
                                onAction = onRetry,
                                modifier = Modifier.testTag("history_error_card")
                            )
                        }
                        is UiState.Success -> {
                            val baseSource = when {
                                searchQuery.isNotBlank() && searchResults != null -> searchResults
                                paginatedScans != null -> paginatedScans
                                else -> scansState.data
                            }
                            val filtered = filterScans(
                                scans = baseSource,
                                filter = selectedFilter,
                                query = searchQuery,
                                activeRemindersByScanId = activeRemindersByScanId
                            )
                            val weekCutoffMs = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
                            val thisWeekScans = filtered.filter {
                                (it.createdAt?.toDate()?.time ?: 0L) >= weekCutoffMs
                            }
                            val earlierScans = filtered.filter {
                                (it.createdAt?.toDate()?.time ?: 0L) < weekCutoffMs
                            }
                            val hasZeroHistoryOverall = scansState.data.isEmpty() &&
                                paginatedScans.isNullOrEmpty() &&
                                selectedFilter == HistoryFilter.ALL &&
                                searchQuery.isBlank()
                            if (hasZeroHistoryOverall) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = standardTonalSurfaceColor(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("history_empty_card")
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
                                                    .size(72.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }
                                            Text(
                                                text = strings.historyEmptyTitle,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = strings.historyEmptySubtitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                            Button(
                                                onClick = onStartScan,
                                                shape = RoundedCornerShape(16.dp),
                                                colors = appPrimaryButtonColors(),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 52.dp)
                                                    .testTag("history_start_scan_button")
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Camera,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = strings.historyStartScanBtn,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (filtered.isEmpty()) {
                                item {
                                    AppEmptyOrErrorStateCard(
                                        icon = AppIcons.Search,
                                        message = "${strings.historyFilterEmptyTitle} — ${strings.historyFilterEmptySubtitle}",
                                        actionLabel = strings.historyClearFiltersBtn,
                                        actionTag = "history_clear_filters_button",
                                        onAction = {
                                            selectedFilter = HistoryFilter.ALL
                                            searchQuery = ""
                                        },
                                        modifier = Modifier.testTag("history_filter_empty_card")
                                    )
                                }
                            } else {
                                if (thisWeekScans.isNotEmpty()) {
                                    item(key = "header_this_week") {
                                        Text(
                                            text = strings.historyGroupThisWeek,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .testTag("history_group_this_week")
                                        )
                                    }
                                    items(
                                        items = thisWeekScans,
                                        key = { it.id.ifBlank { it.hashCode().toString() } }
                                    ) { scan ->
                                        val scanActiveReminder = activeRemindersByScanId[scan.id]
                                        RecentScanCard(
                                            scan = scan,
                                            strings = strings,
                                            language = language,
                                            activeReminder = scanActiveReminder,
                                            showReminderBar = true,
                                            onReminderBarClick = {
                                                reminderTargetPair = scan to scanActiveReminder
                                            },
                                            onClick = { onSelectScan(scan) }
                                        )
                                    }
                                }
                                if (earlierScans.isNotEmpty()) {
                                    item(key = "header_earlier") {
                                        Text(
                                            text = strings.historyGroupEarlier,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .testTag("history_group_earlier")
                                        )
                                    }
                                    items(
                                        items = earlierScans,
                                        key = { it.id.ifBlank { it.hashCode().toString() } }
                                    ) { scan ->
                                        val scanActiveReminder = activeRemindersByScanId[scan.id]
                                        RecentScanCard(
                                            scan = scan,
                                            strings = strings,
                                            language = language,
                                            activeReminder = scanActiveReminder,
                                            showReminderBar = true,
                                            onReminderBarClick = {
                                                reminderTargetPair = scan to scanActiveReminder
                                            },
                                            onClick = { onSelectScan(scan) }
                                        )
                                    }
                                }
                                if (searchQuery.isBlank() && selectedFilter != HistoryFilter.WITH_REMINDERS) {
                                    if (isLoadingMoreScans) {
                                        item(key = "history_loading_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp)
                                                    .testTag("history_loading_more_indicator"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(26.dp))
                                            }
                                        }
                                    } else if (hasMoreScans && onLoadMoreScans != null) {
                                        item(key = "history_load_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                FilledTonalButton(
                                                    onClick = onLoadMoreScans,
                                                    shape = RoundedCornerShape(50),
                                                    colors = appTonalButtonColors(),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("history_load_more_button")
                                                ) {
                                                    Text(strings.loadMoreScansBtn)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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
                listPaneContent(
                    Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                )
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                    color = elevatedTonalSurfaceColor(),
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(top = 12.dp, bottom = 12.dp, end = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .testTag("history_detail_pane")
                ) {
                    if (selectedScan == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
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
                                        imageVector = AppIcons.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    text = strings.historySelectPromptTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.historySelectPromptSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        HistoryScanDetailBody(
                            selectedScan = selectedScan,
                            strings = strings,
                            language = language,
                            isOnline = isOnline,
                            followUpState = followUpState,
                            cachedNearbyAgro = cachedNearbyAgro,
                            isTranslating = isTranslating,
                            activeReminder = activeRemindersByScanId[selectedScan.id],
                            checkedActionSteps = checkedActionStepsForScan(selectedScan.id),
                            onToggleActionStepDone = onToggleActionStepDone?.let { cb ->
                                { stepIdx -> cb(selectedScan, stepIdx) }
                            },
                            onClose = { onSelectScan(null) },
                            onDeleteRequest = { deleteCandidateId = selectedScan.id },
                            onAskFollowUp = onAskFollowUp,
                            onScheduleReminderClick = {
                                reminderTargetPair = selectedScan to activeRemindersByScanId[selectedScan.id]
                            },
                            onMarkTreatmentStarted = onMarkTreatmentStarted,
                            onOpenNearby = {
                                onSelectScan(null)
                                onOpenNearby()
                            },
                            onReauthenticateClick = onReauthenticateClick,
                            onSubmitFeedback = onSubmitFeedback,
                            onLoadFullPhoto = onLoadFullPhoto,
                            activePlan = activePlansByScanId[selectedScan.id],
                            localUnitSettings = localUnitSettings,
                            nearestOfficeWithPhone = nearestOfficeWithPhone,
                            onStartTreatmentPlan = onStartTreatmentPlan,
                            onTogglePlanStep = onTogglePlanStep,
                            onUpdatePlanCheckpoints = onUpdatePlanCheckpoints,
                            onTakeFollowUpPhoto = onTakeFollowUpPhoto,
                            onOpenInGuide = onOpenInGuide,
                            onSubmitStructuredFeedback = onSubmitStructuredFeedback
                        )
                    }
                }
            }
        } else {
            listPaneContent(Modifier.fillMaxSize())
        }

        if (!isExpanded && selectedScan != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { onSelectScan(null) },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                HistoryScanDetailBody(
                    selectedScan = selectedScan,
                    strings = strings,
                    language = language,
                    isOnline = isOnline,
                    followUpState = followUpState,
                    cachedNearbyAgro = cachedNearbyAgro,
                    isTranslating = isTranslating,
                    activeReminder = activeRemindersByScanId[selectedScan.id],
                    checkedActionSteps = checkedActionStepsForScan(selectedScan.id),
                    onToggleActionStepDone = onToggleActionStepDone?.let { cb ->
                        { stepIdx -> cb(selectedScan, stepIdx) }
                    },
                    onClose = { onSelectScan(null) },
                    onDeleteRequest = { deleteCandidateId = selectedScan.id },
                    onAskFollowUp = onAskFollowUp,
                    onScheduleReminderClick = {
                        reminderTargetPair = selectedScan to activeRemindersByScanId[selectedScan.id]
                    },
                    onMarkTreatmentStarted = onMarkTreatmentStarted,
                    onOpenNearby = {
                        onSelectScan(null)
                        onOpenNearby()
                    },
                    onReauthenticateClick = onReauthenticateClick,
                    onSubmitFeedback = onSubmitFeedback,
                    onLoadFullPhoto = onLoadFullPhoto,
                    activePlan = activePlansByScanId[selectedScan.id],
                    localUnitSettings = localUnitSettings,
                    nearestOfficeWithPhone = nearestOfficeWithPhone,
                    onStartTreatmentPlan = onStartTreatmentPlan,
                    onTogglePlanStep = onTogglePlanStep,
                    onUpdatePlanCheckpoints = onUpdatePlanCheckpoints,
                    onTakeFollowUpPhoto = onTakeFollowUpPhoto,
                    onOpenInGuide = onOpenInGuide,
                    onSubmitStructuredFeedback = onSubmitStructuredFeedback
                )
            }
        }
    }

    val reminderPair = reminderTargetPair
    if (reminderPair != null) {
        val (reminderScan, existingReminder) = reminderPair
        SetCareReminderDialog(
            scan = reminderScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            existingReminder = existingReminder,
            previousReminders = allReminders,
            onDismiss = { reminderTargetPair = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                if (existingReminder != null) {
                    onUpdateReminder(existingReminder.id, triggerAtMs, repeatRule, customDays, note)
                } else {
                    onScheduleReminder(reminderScan, triggerAtMs, repeatRule, customDays, note)
                }
                reminderTargetPair = null
            }
        )
    }

    if (deleteCandidateId != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidateId = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = strings.historyDeleteConfirmTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = strings.historyDeleteConfirmBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = deleteCandidateId
                        deleteCandidateId = null
                        if (id != null) {
                            onDeleteScan(id)
                            onSelectScan(null)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidateId = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun HistoryScanDetailBody(
    selectedScan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    followUpState: FollowUpUiState,
    cachedNearbyAgro: NearbyAgroCacheEntity?,
    isTranslating: Boolean,
    activeReminder: CareReminder?,
    checkedActionSteps: Set<Int>,
    onToggleActionStepDone: ((Int) -> Unit)?,
    onClose: () -> Unit,
    onDeleteRequest: () -> Unit,
    onAskFollowUp: (ScanRecord, String) -> Unit,
    onScheduleReminderClick: () -> Unit,
    onMarkTreatmentStarted: (ScanRecord) -> Unit,
    onOpenNearby: () -> Unit,
    onReauthenticateClick: () -> Unit,
    onSubmitFeedback: (ScanRecord, Boolean, FeedbackReason?) -> Unit,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    activePlan: TreatmentPlan? = null,
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    nearestOfficeWithPhone: NearbyPlace? = null,
    onStartTreatmentPlan: ((ScanRecord) -> Unit)? = null,
    onTogglePlanStep: ((String, String) -> Unit)? = null,
    onUpdatePlanCheckpoints: ((String, List<Int>, ScanRecord) -> Unit)? = null,
    onTakeFollowUpPhoto: ((ScanRecord) -> Unit)? = null,
    onOpenInGuide: ((String) -> Unit)? = null,
    onSubmitStructuredFeedback: ((ScanRecord, String, String?, String?, Boolean, FeedbackReason?) -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onClose,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("history_close_detail_button")
            ) {
                Text(strings.close, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selectedScan.id.isNotBlank()) {
                IconButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("history_delete_scan_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Trash,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        DiagnosisDetailContent(
            scan = selectedScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            followUpState = followUpState,
            onAskFollowUp = { q -> onAskFollowUp(selectedScan, q) },
            onSetReminderClick = onScheduleReminderClick,
            onMarkTreatmentStarted = { onMarkTreatmentStarted(selectedScan) },
            cachedNearbyAgro = cachedNearbyAgro,
            isTranslating = isTranslating,
            activeReminder = activeReminder,
            onReminderBarClick = onScheduleReminderClick,
            onViewAllNearbyMapClick = onOpenNearby,
            onReauthenticateClick = onReauthenticateClick,
            onSubmitFeedback = { helpful, reason ->
                onSubmitFeedback(selectedScan, helpful, reason)
            },
            checkedActionSteps = checkedActionSteps,
            onToggleActionStepDone = onToggleActionStepDone,
            onLoadFullPhoto = onLoadFullPhoto,
            activePlan = activePlan,
            localUnitSettings = localUnitSettings,
            nearestOfficeWithPhone = nearestOfficeWithPhone,
            onStartTreatmentPlan = onStartTreatmentPlan?.let { cb -> { cb(selectedScan) } },
            onTogglePlanStep = activePlan?.let { plan ->
                onTogglePlanStep?.let { cb -> { stepId -> cb(plan.id, stepId) } }
            },
            onUpdatePlanCheckpoints = activePlan?.let { plan ->
                onUpdatePlanCheckpoints?.let { cb -> { days -> cb(plan.id, days, selectedScan) } }
            },
            onTakeFollowUpPhoto = onTakeFollowUpPhoto?.let { cb -> { cb(selectedScan) } },
            onOpenInGuide = onOpenInGuide,
            onSubmitStructuredFeedback = onSubmitStructuredFeedback?.let { cb ->
                { verdict, cropId, diseaseId, consent, reason ->
                    cb(selectedScan, verdict, cropId, diseaseId, consent, reason)
                }
            }
        )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun filterScans(
    scans: List<ScanRecord>,
    filter: HistoryFilter,
    query: String,
    activeRemindersByScanId: Map<String, CareReminder>
): List<ScanRecord> {
    val byStatus = when (filter) {
        HistoryFilter.ALL -> scans
        HistoryFilter.HEALTHY -> scans.filter { it.statusEnum() == HealthStatus.HEALTHY }
        HistoryFilter.MILD -> scans.filter { it.statusEnum() == HealthStatus.MILD }
        HistoryFilter.SEVERE -> scans.filter { it.statusEnum() == HealthStatus.SEVERE }
        HistoryFilter.WITH_REMINDERS -> scans.filter { activeRemindersByScanId.containsKey(it.id) }
    }
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return byStatus
    return byStatus.filter { scan ->
        scan.diseaseName.contains(trimmed, ignoreCase = true) ||
            scan.cropDisplayName.contains(trimmed, ignoreCase = true) ||
            (scan.cropVariety?.contains(trimmed, ignoreCase = true) == true) ||
            (scan.farmName?.contains(trimmed, ignoreCase = true) == true) ||
            (scan.locationLabel?.contains(trimmed, ignoreCase = true) == true) ||
            scan.scientificName.contains(trimmed, ignoreCase = true) ||
            scan.summary.contains(trimmed, ignoreCase = true)
    }
}
