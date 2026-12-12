package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import java.util.Date

enum class ReminderHubFilter {
    UPCOMING,
    COMPLETED,
    ALL
}

@Composable
fun ReminderBar(
    scanId: String,
    activeReminder: CareReminder?,
    strings: UiStrings,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasReminder = activeReminder != null
    val mildColors = statusMildColors()
    val containerColor = if (hasReminder) {
        mildColors.container
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (hasReminder) {
        mildColors.content
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderStroke = if (hasReminder) {
        BorderStroke(1.dp, mildColors.content.copy(alpha = 0.30f))
    } else {
        appCardBorder()
    }
    val leftLabel = if (activeReminder != null) {
        val formattedTime = remember(activeReminder.triggerAtEpochMs, language) {
            formatTimestamp(Date(activeReminder.triggerAtEpochMs), language)
        }
        String.format(strings.reminderBarNextFmt, formattedTime)
    } else {
        strings.reminderBarNoReminder
    }

    val safeTagId = scanId.ifBlank { "active" }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("reminder_bar_$safeTagId")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AppIcons.Bell,
                contentDescription = strings.actionSetCareReminder,
                tint = if (hasReminder) contentColor else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = if (hasReminder) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onClick)
                    .testTag("reminder_bar_action_$safeTagId")
            ) {
                Text(
                    text = strings.reminderBarSetOrEdit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderHubSheet(
    allReminders: List<CareReminder>,
    strings: UiStrings,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (CareReminder) -> Unit,
    onMarkDone: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onOpenScan: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilter by remember { mutableStateOf(ReminderHubFilter.UPCOMING) }

    val filtered = remember(allReminders, selectedFilter) {
        when (selectedFilter) {
            ReminderHubFilter.UPCOMING -> allReminders
                .filter {
                    val s = it.statusEnum()
                    s == ReminderStatus.PENDING || s == ReminderStatus.SNOOZED
                }
                .sortedBy { it.triggerAtEpochMs }
            ReminderHubFilter.COMPLETED -> allReminders
                .filter {
                    val s = it.statusEnum()
                    s == ReminderStatus.DONE || s == ReminderStatus.DISMISSED
                }
                .sortedByDescending { it.completedAtEpochMs ?: it.updatedAtEpochMs }
            ReminderHubFilter.ALL -> allReminders.sortedWith(
                compareBy<CareReminder> {
                    val s = it.statusEnum()
                    s != ReminderStatus.PENDING && s != ReminderStatus.SNOOZED
                }.thenBy { it.triggerAtEpochMs }
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("reminder_hub_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Bell,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.reminderHubTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.reminderHubTapEditHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onAddReminder,
                    shape = RoundedCornerShape(14.dp),
                    colors = appPrimaryButtonColors(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reminder_hub_add_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.homeRemindersAddBtn,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_hub_close_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val upcomingSel = selectedFilter == ReminderHubFilter.UPCOMING
                FilterChip(
                    selected = upcomingSel,
                    onClick = { selectedFilter = ReminderHubFilter.UPCOMING },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(upcomingSel),
                    label = { Text(strings.reminderHubFilterUpcoming) },
                    modifier = Modifier.testTag("reminder_hub_filter_upcoming")
                )
                val completedSel = selectedFilter == ReminderHubFilter.COMPLETED
                FilterChip(
                    selected = completedSel,
                    onClick = { selectedFilter = ReminderHubFilter.COMPLETED },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(completedSel),
                    label = { Text(strings.reminderHubFilterCompleted) },
                    modifier = Modifier.testTag("reminder_hub_filter_completed")
                )
                val allSel = selectedFilter == ReminderHubFilter.ALL
                FilterChip(
                    selected = allSel,
                    onClick = { selectedFilter = ReminderHubFilter.ALL },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(allSel),
                    label = { Text(strings.reminderHubFilterAll) },
                    modifier = Modifier.testTag("reminder_hub_filter_all")
                )
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = appCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("reminder_hub_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Bell,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (selectedFilter == ReminderHubFilter.COMPLETED) {
                                strings.reminderHubEmptyCompleted
                            } else {
                                strings.homeRemindersEmptyTitle
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedFilter != ReminderHubFilter.COMPLETED) {
                            Text(
                                text = strings.homeRemindersEmptyDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val swipeScope = rememberCoroutineScope()
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                ) {
                    items(filtered, key = { it.id }) { reminder ->
                        val isUpcoming = reminder.statusEnum() == ReminderStatus.PENDING ||
                            reminder.statusEnum() == ReminderStatus.SNOOZED
                        val dismissState = rememberSwipeToDismissBoxState()

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = isUpcoming,
                            enableDismissFromEndToStart = true,
                            onDismiss = { target ->
                                when (target) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        if (isUpcoming) {
                                            onMarkDone(reminder.id)
                                            if (selectedFilter != ReminderHubFilter.UPCOMING) {
                                                swipeScope.launch { dismissState.reset() }
                                            }
                                        } else {
                                            swipeScope.launch { dismissState.reset() }
                                        }
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        onDeleteReminder(reminder.id)
                                    }
                                    SwipeToDismissBoxValue.Settled -> Unit
                                }
                            },
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                val isDoneSwipe = direction == SwipeToDismissBoxValue.StartToEnd
                                val healthyColors = statusHealthyColors()
                                val severeColors = statusSevereColors()
                                val bg = if (isDoneSwipe) healthyColors.container else severeColors.container
                                val fg = if (isDoneSwipe) healthyColors.content else severeColors.content
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = if (isDoneSwipe) Arrangement.Start else Arrangement.End
                                    ) {
                                        Icon(
                                            imageVector = if (isDoneSwipe) AppIcons.CheckCircle else AppIcons.Trash,
                                            contentDescription = if (isDoneSwipe) strings.reminderActionDone else strings.delete,
                                            tint = fg,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isDoneSwipe) strings.reminderActionDone else strings.delete,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = fg,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            ReminderHubCard(
                                reminder = reminder,
                                isUpcoming = isUpcoming,
                                strings = strings,
                                language = language,
                                onEdit = { onEditReminder(reminder) },
                                onMarkDone = { onMarkDone(reminder.id) },
                                onDelete = { onDeleteReminder(reminder.id) },
                                onOpenScan = { onOpenScan(reminder.scanId) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderHubCard(
    reminder: CareReminder,
    isUpcoming: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onEdit: () -> Unit,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit,
    onOpenScan: () -> Unit
) {
    val healthyColors = statusHealthyColors()
    val mildColors = statusMildColors()
    val severeColors = statusSevereColors()
    val isDueNow = isUpcoming && reminder.triggerAtEpochMs <= System.currentTimeMillis()
    val timeText = remember(reminder.triggerAtEpochMs, language) {
        formatTimestamp(Date(reminder.triggerAtEpochMs), language)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
            .testTag("reminder_hub_card_${reminder.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${reminder.cropDisplayName} • ${reminder.diseaseName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            !isUpcoming -> MaterialTheme.colorScheme.onSurfaceVariant
                            isDueNow -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }

                when {
                    !isUpcoming -> Surface(
                        color = healthyColors.container,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = strings.reminderCompletedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = healthyColors.content,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    isDueNow -> Surface(
                        color = severeColors.container,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = strings.reminderDueNowBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = severeColors.content,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    reminder.statusEnum() == ReminderStatus.SNOOZED -> Surface(
                        color = mildColors.container,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = strings.reminderSnoozedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = mildColors.content,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (!reminder.note.isNullOrBlank()) {
                Text(
                    text = reminder.note,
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
                val repeatRule = reminder.repeatEnum()
                if (repeatRule != RepeatRule.ONCE) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = repeatRule.label(strings, reminder.customIntervalDays?.toInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reminder_hub_edit_${reminder.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.reminderHubEditBtn, style = MaterialTheme.typography.labelMedium)
                }

                if (isUpcoming) {
                    OutlinedButton(
                        onClick = onMarkDone,
                        shape = RoundedCornerShape(12.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reminder_hub_done_${reminder.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.reminderActionDone, style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (reminder.scanId.isNotBlank() && reminder.scanId != "general_plot_care") {
                    TextButton(
                        onClick = onOpenScan,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reminder_hub_view_scan_${reminder.id}")
                    ) {
                        Text(
                            text = strings.reminderHubViewScanBtn,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_hub_delete_${reminder.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.Trash,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
