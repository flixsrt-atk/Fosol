package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.CareReminder
import com.example.data.model.HealthStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.viewmodel.BeforeAfterUiState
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
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    isTranslating: Boolean = false,
    onSelectScan: (ScanRecord?) -> Unit,
    onDeleteScan: (String) -> Unit,
    onAskFollowUp: (ScanRecord, String) -> Unit,
    onStartScan: () -> Unit,
    onMarkTreatmentStarted: (ScanRecord) -> Unit = {},
    onScheduleReminder: (ScanRecord, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onTakeFollowUpScan: (ScanRecord) -> Unit = {},
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    allReminders: List<CareReminder> = emptyList(),
    onUpdateReminder: (String, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onOpenReminderHub: () -> Unit = {},
    onOpenNearby: () -> Unit = {},
    beforeAfterState: BeforeAfterUiState = BeforeAfterUiState(),
    onSyncBeforeAfter: (ScanRecord?, ScanRecord?) -> Unit = { _, _ -> },
    onSelectAfterPhotoUri: (ScanRecord, Uri) -> Unit = { _, _ -> },
    onRemoveAfterPhoto: (ScanRecord) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var deleteCandidateId by remember { mutableStateOf<String?>(null) }
    var reminderTargetPair by remember { mutableStateOf<Pair<ScanRecord, CareReminder?>?>(null) }

    val allScans = (scansState as? UiState.Success)?.data.orEmpty()
    val resolvedFollowUpForSelected = selectedScan?.let { sel ->
        sel.lastFollowUpScanId?.let { fId ->
            allScans.firstOrNull { it.id == fId }
        } ?: allScans.firstOrNull {
            sel.id.isNotBlank() && it.parentScanId == sel.id
        }
    }
    LaunchedEffect(selectedScan?.id, resolvedFollowUpForSelected?.id) {
        onSyncBeforeAfter(selectedScan, resolvedFollowUpForSelected)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.historyTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onOpenReminderHub,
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
                            text = strings.historyFilterReminders,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = scansState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = when (selectedFilter) {
                        HistoryFilter.ALL -> scansState.data
                        HistoryFilter.HEALTHY -> scansState.data.filter { it.statusEnum() == HealthStatus.HEALTHY }
                        HistoryFilter.MILD -> scansState.data.filter { it.statusEnum() == HealthStatus.MILD }
                        HistoryFilter.SEVERE -> scansState.data.filter { it.statusEnum() == HealthStatus.SEVERE }
                        HistoryFilter.WITH_REMINDERS -> scansState.data.filter { activeRemindersByScanId.containsKey(it.id) }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = appCardBorder(),
                                elevation = appCardElevation(),
                                modifier = Modifier.fillMaxWidth()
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
                                            .size(80.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                    Text(
                                        text = strings.historyEmptyTitle,
                                        style = MaterialTheme.typography.titleLarge,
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
                                        shape = RoundedCornerShape(18.dp),
                                        colors = appPrimaryButtonColors(),
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("history_start_scan_button")
                                    ) {
                                        Text(
                                            text = strings.historyStartScanBtn,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { it.hashCode().toString() } }) { scan ->
                            val scanActiveReminder = activeRemindersByScanId[scan.id]
                            RecentScanCard(
                                scan = scan,
                                strings = strings,
                                language = language,
                                activeReminder = scanActiveReminder,
                                showReminderBar = true,
                                onReminderBarClick = { reminderTargetPair = scan to scanActiveReminder },
                                onClick = { onSelectScan(scan) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedScan != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onSelectScan(null) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onSelectScan(null) }) {
                        Text(strings.close)
                    }
                    if (selectedScan.id.isNotBlank()) {
                        IconButton(
                            onClick = { deleteCandidateId = selectedScan.id },
                            modifier = Modifier.testTag("history_delete_scan_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Trash,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                val followUpScan = resolvedFollowUpForSelected

                val selectedActiveReminder = activeRemindersByScanId[selectedScan.id]
                DiagnosisDetailContent(
                    scan = selectedScan,
                    strings = strings,
                    language = language,
                    isOnline = isOnline,
                    followUpState = followUpState,
                    onAskFollowUp = { q -> onAskFollowUp(selectedScan, q) },
                    followUpScan = followUpScan,
                    beforeAfterState = beforeAfterState,
                    onSelectAfterPhotoUri = { uri -> onSelectAfterPhotoUri(selectedScan, uri) },
                    onRemoveAfterPhoto = { onRemoveAfterPhoto(selectedScan) },
                    onSetReminderClick = {
                        reminderTargetPair = selectedScan to selectedActiveReminder
                    },
                    onMarkTreatmentStarted = { onMarkTreatmentStarted(selectedScan) },
                    onTakeFollowUpScan = {
                        onSelectScan(null)
                        onTakeFollowUpScan(selectedScan)
                    },
                    onOpenFollowUpScan = { followUp ->
                        onSelectScan(followUp)
                    },
                    cachedNearbyAgro = cachedNearbyAgro,
                    isTranslating = isTranslating,
                    activeReminder = selectedActiveReminder,
                    onReminderBarClick = {
                        reminderTargetPair = selectedScan to selectedActiveReminder
                    },
                    onViewAllNearbyMapClick = {
                        onSelectScan(null)
                        onOpenNearby()
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))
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
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidateId = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
