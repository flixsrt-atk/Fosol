package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.offline.ScanImageCodec
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import com.example.ui.theme.treatedBadgeColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun DiagnosisQuickActionsRow(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage,
    onSetReminderClick: (() -> Unit)?,
    onMarkTreatmentStarted: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (onSetReminderClick == null && onMarkTreatmentStarted == null && scan.treatmentStartedAt == null) {
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (onSetReminderClick != null) {
                Button(
                    onClick = onSetReminderClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("set_care_reminder_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.actionSetCareReminder,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (scan.treatmentStartedAt == null && onMarkTreatmentStarted != null && scan.id.isNotBlank()) {
                OutlinedButton(
                    onClick = onMarkTreatmentStarted,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("mark_treated_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.actionMarkTreated,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (scan.treatmentStartedAt != null) {
            val treatedColors = treatedBadgeColors()
            val formattedTime = formatTimestamp(scan.treatmentStartedAt.toDate(), language)
            Surface(
                color = treatedColors.container,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, treatedColors.content.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("treatment_started_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = treatedColors.content,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = String.format(strings.treatmentStartedBadgeFmt, formattedTime),
                        style = MaterialTheme.typography.labelLarge,
                        color = treatedColors.content,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun BeforeAfterRecoveryCard(
    scan: ScanRecord,
    followUpScan: ScanRecord?,
    strings: UiStrings,
    onTakeFollowUpScan: (() -> Unit)?,
    onOpenFollowUpScan: ((ScanRecord) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val beforeBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(scan.imageBase64),
        key1 = scan.imageBase64
    ) {
        if (value == null && !scan.imageBase64.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
        }
    }
    val afterBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(followUpScan?.imageBase64),
        key1 = followUpScan?.imageBase64
    ) {
        val raw = followUpScan?.imageBase64
        if (value == null && !raw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(raw)
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("before_after_recovery_card")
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
                    imageVector = Icons.Rounded.Compare,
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

            val recoveryPct = scan.recoveryProbability?.toInt()?.coerceIn(0, 100)
            if (recoveryPct != null) {
                val healthyColors = statusHealthyColors()
                val mildColors = statusMildColors()
                val severeColors = statusSevereColors()
                val barColor = when {
                    recoveryPct >= 80 -> healthyColors.content
                    recoveryPct >= 50 -> mildColors.content
                    else -> severeColors.content
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.recoveryProbabilityLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$recoveryPct%",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlusJakartaFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { recoveryPct / 100f },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Before photo column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.beforeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    val beforeImg = beforeBitmap
                    if (beforeImg != null) {
                        Image(
                            bitmap = beforeImg.asImageBitmap(),
                            contentDescription = strings.beforeLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = cropIconFor(scan.cropEnum()),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                // Follow-Up photo column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.afterFollowUpLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (followUpScan != null) {
                        val afterImg = afterBitmap
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (onOpenFollowUpScan != null) {
                                        Modifier.clickable { onOpenFollowUpScan(followUpScan) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("followup_scan_preview_card")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (afterImg != null) {
                                    Image(
                                        bitmap = afterImg.asImageBitmap(),
                                        contentDescription = strings.afterFollowUpLabel,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                ) {
                                    HealthStatusBadge(
                                        status = followUpScan.statusEnum(),
                                        strings = strings
                                    )
                                }
                            }
                        }
                        if (onOpenFollowUpScan != null) {
                            Text(
                                text = strings.tapToViewFollowUpHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { onOpenFollowUpScan(followUpScan) }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (onTakeFollowUpScan != null && scan.id.isNotBlank()) {
                                        Modifier.clickable(onClick = onTakeFollowUpScan)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddAPhoto,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.noFollowUpYetDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (onTakeFollowUpScan != null && scan.id.isNotBlank()) {
                OutlinedButton(
                    onClick = onTakeFollowUpScan,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("take_followup_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.takeFollowUpScanBtn,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetCareReminderDialog(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (triggerAtEpochMs: Long, repeatRule: RepeatRule, customIntervalDays: Int?, note: String?) -> Unit
) {
    val defaultTriggerMs = remember { presetMorningEpochMs(daysAhead = 1) }
    var selectedTriggerMs by remember { mutableLongStateOf(defaultTriggerMs) }
    var selectedRepeat by remember { mutableStateOf(RepeatRule.ONCE) }
    var customDaysInput by remember { mutableStateOf("2") }
    var noteInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val locale = remember(language) {
        if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    }
    val dateLabel = remember(selectedTriggerMs, locale) {
        SimpleDateFormat("dd MMM yyyy", locale).format(Date(selectedTriggerMs))
    }
    val timeLabel = remember(selectedTriggerMs, locale) {
        SimpleDateFormat("hh:mm a", locale).format(Date(selectedTriggerMs))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.reminderDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${scan.cropDisplayName} • ${scan.diseaseName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = strings.reminderQuickPresetsLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            selectedTriggerMs = presetMorningEpochMs(daysAhead = 1)
                            validationError = null
                        },
                        label = { Text(strings.reminderPresetTomorrowMorning) },
                        modifier = Modifier.testTag("reminder_preset_tomorrow")
                    )
                    AssistChip(
                        onClick = {
                            selectedTriggerMs = presetMorningEpochMs(daysAhead = 3)
                            validationError = null
                        },
                        label = { Text(strings.reminderPresetIn3Days) },
                        modifier = Modifier.testTag("reminder_preset_3days")
                    )
                    AssistChip(
                        onClick = {
                            selectedTriggerMs = presetMorningEpochMs(daysAhead = 7)
                            validationError = null
                        },
                        label = { Text(strings.reminderPresetIn1Week) },
                        modifier = Modifier.testTag("reminder_preset_1week")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("reminder_pick_date_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = strings.reminderDateLabel,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("reminder_pick_time_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = strings.reminderTimeLabel,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = strings.reminderRepeatLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepeatRule.entries.forEach { rule ->
                        val chipLabel = if (rule == RepeatRule.CUSTOM) {
                            strings.reminderRepeatCustom
                        } else {
                            rule.label(strings)
                        }
                        FilterChip(
                            selected = selectedRepeat == rule,
                            onClick = {
                                selectedRepeat = rule
                                validationError = null
                            },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("reminder_repeat_${rule.wireName.lowercase()}")
                        )
                    }
                }

                if (selectedRepeat == RepeatRule.CUSTOM) {
                    OutlinedTextField(
                        value = customDaysInput,
                        onValueChange = { raw ->
                            customDaysInput = raw.filter { it.isDigit() }.take(2)
                            validationError = null
                        },
                        label = { Text(strings.reminderCustomDaysLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_custom_days_input")
                    )
                }

                VoiceOutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    language = language,
                    isOnline = isOnline,
                    strings = strings,
                    labelText = strings.reminderNoteLabel,
                    placeholderText = strings.reminderNoteHint,
                    singleLine = false,
                    maxLines = 2,
                    maxLength = 300,
                    shape = RoundedCornerShape(14.dp),
                    testTagPrefix = "reminder_note_input",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_note_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    if (selectedTriggerMs <= now + 30_000L) {
                        validationError = strings.reminderFutureError
                        return@Button
                    }
                    val customDays = if (selectedRepeat == RepeatRule.CUSTOM) {
                        val parsed = customDaysInput.toIntOrNull()
                        if (parsed == null || parsed !in 1..90) {
                            validationError = strings.reminderCustomDaysError
                            return@Button
                        }
                        parsed
                    } else {
                        null
                    }
                    onConfirm(
                        selectedTriggerMs,
                        selectedRepeat,
                        customDays,
                        noteInput.trim().takeIf { it.isNotBlank() }
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reminder_save_button")
            ) {
                Text(strings.reminderSaveButton)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reminder_cancel_button")
            ) {
                Text(strings.cancel)
            }
        }
    )

    if (showDatePicker) {
        val localCal = Calendar.getInstance().apply { timeInMillis = selectedTriggerMs }
        val utcMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
        val todayUtcMidnight = remember {
            val nowCal = Calendar.getInstance()
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    nowCal.get(Calendar.YEAR),
                    nowCal.get(Calendar.MONTH),
                    nowCal.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = utcMidnight,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= todayUtcMidnight
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenUtc = datePickerState.selectedDateMillis
                        if (chosenUtc != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = chosenUtc
                            }
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = selectedTriggerMs
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            selectedTriggerMs = merged.timeInMillis
                            validationError = null
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(strings.reminderSaveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancel)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedTriggerMs }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.reminderTimeLabel) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val merged = Calendar.getInstance().apply {
                            timeInMillis = selectedTriggerMs
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        selectedTriggerMs = merged.timeInMillis
                        validationError = null
                        showTimePicker = false
                    }
                ) {
                    Text(strings.reminderSaveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeCareRemindersCard(
    reminders: List<CareReminder>,
    canScheduleExactAlarms: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onDone: (String) -> Unit,
    onSnooze: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenScan: (String) -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onAddReminderClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val nowMs = remember(reminders) { System.currentTimeMillis() }
    val mildColors = statusMildColors()

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_care_reminders_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = strings.homeRemindersTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onAddReminderClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_add_reminder_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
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
            }

            if (!canScheduleExactAlarms && reminders.isNotEmpty()) {
                Surface(
                    color = mildColors.container,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, mildColors.content.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.reminderExactAlarmPrompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = mildColors.content,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onRequestExactAlarmPermission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("enable_exact_alarm_button")
                        ) {
                            Text(
                                text = strings.reminderExactAlarmEnableBtn,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (reminders.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.homeRemindersEmptyTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.homeRemindersEmptyDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                reminders.take(5).forEach { reminder ->
                    HomeCareReminderRow(
                        reminder = reminder,
                        isDueNow = reminder.triggerAtEpochMs <= nowMs,
                        strings = strings,
                        language = language,
                        onDone = { onDone(reminder.id) },
                        onSnooze = { onSnooze(reminder.id) },
                        onDelete = { onDelete(reminder.id) },
                        onOpenScan = { onOpenScan(reminder.scanId) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeCareReminderRow(
    reminder: CareReminder,
    isDueNow: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onDone: () -> Unit,
    onSnooze: () -> Unit,
    onDelete: () -> Unit,
    onOpenScan: () -> Unit
) {
    val thumbBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(reminder.imageThumbBase64),
        key1 = reminder.imageThumbBase64
    ) {
        val raw = reminder.imageThumbBase64
        if (value == null && !raw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(raw)
        }
    }

    val isSnoozed = reminder.statusEnum() == ReminderStatus.SNOOZED
    val repeatRule = reminder.repeatEnum()
    val timeText = remember(reminder.triggerAtEpochMs, language) {
        formatTimestamp(Date(reminder.triggerAtEpochMs), language)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenScan)
            .testTag("reminder_row_${reminder.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val bmp = thumbBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = reminder.cropDisplayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
                        color = if (isDueNow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    if (!reminder.note.isNullOrBlank()) {
                        Text(
                            text = reminder.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_delete_${reminder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDueNow) {
                    val severeColors = statusSevereColors()
                    ReminderBadgePill(
                        text = strings.reminderDueNowBadge,
                        bg = severeColors.container,
                        fg = severeColors.content
                    )
                } else if (isSnoozed) {
                    val mildColors = statusMildColors()
                    ReminderBadgePill(
                        text = strings.reminderSnoozedBadge,
                        bg = mildColors.container,
                        fg = mildColors.content
                    )
                }
                if (repeatRule != RepeatRule.ONCE) {
                    ReminderBadgePill(
                        text = repeatRule.label(strings, reminder.customIntervalDays?.toInt()),
                        bg = MaterialTheme.colorScheme.primaryContainer,
                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Rounded.Repeat
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reminder_done_${reminder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.reminderActionDone,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reminder_snooze_${reminder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.reminderActionSnooze,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderBadgePill(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun presetMorningEpochMs(daysAhead: Int): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysAhead)
        set(Calendar.HOUR_OF_DAY, 8)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

@Composable
fun QuickReminderScanPickerDialog(
    scans: List<ScanRecord>,
    strings: UiStrings,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelectScan: (ScanRecord) -> Unit
) {
    val generalScan = remember(strings, language) {
        ScanRecord(
            id = "general_plot_care",
            cropDisplayName = strings.reminderPickerGeneralCrop,
            diseaseName = strings.reminderPickerGeneralCare,
            languageCode = language.code
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.reminderPickerDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectScan(generalScan) }
                        .testTag("reminder_picker_general_care")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.reminderPickerGeneralCrop,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = strings.reminderPickerGeneralCare,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                scans.take(10).forEach { scan ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectScan(scan) }
                            .testTag("reminder_picker_scan_${scan.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${scan.cropDisplayName} • ${scan.diseaseName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val dateText = formatTimestamp(scan.createdAt?.toDate(), language)
                            if (dateText.isNotBlank()) {
                                Text(
                                    text = dateText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
