package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.RecoveryTrend
import com.example.data.offline.ScanImageCodec
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appAssistChipColors
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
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
import com.example.ui.theme.treatedBadgeColors
import com.example.ui.viewmodel.BeforeAfterUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    modifier: Modifier = Modifier,
    onShareClick: (() -> Unit)? = null,
    onReadAloudClick: (() -> Unit)? = null,
    isReadingAloud: Boolean = false
) {
    val markTreatment = onMarkTreatmentStarted.takeIf { scan.treatmentStartedAt == null && scan.id.isNotBlank() }
    val showMarkTreated = markTreatment != null
    if (onSetReminderClick == null &&
        !showMarkTreated &&
        scan.treatmentStartedAt == null &&
        onShareClick == null &&
        onReadAloudClick == null
    ) {
        return
    }
    val largeFont = LocalDensity.current.fontScale >= 1.45f

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (markTreatment != null || onSetReminderClick != null) {
            if (largeFont && markTreatment != null && onSetReminderClick != null) {
                // Vertical stack keeps large Bangla CTAs readable without ellipsis at 2.0x font scale
                Button(
                    onClick = markTreatment,
                    shape = RoundedCornerShape(16.dp),
                    colors = appPrimaryButtonColors(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("mark_treated_button")
                ) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.actionMarkTreated,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                FilledTonalButton(
                    onClick = onSetReminderClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = appTonalButtonColors(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("set_care_reminder_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Bell,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.actionSetCareReminder,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (markTreatment != null) {
                        Button(
                            onClick = markTreatment,
                            shape = RoundedCornerShape(16.dp),
                            colors = appPrimaryButtonColors(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .heightIn(min = 52.dp)
                                .testTag("mark_treated_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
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

                    if (onSetReminderClick != null) {
                        FilledTonalButton(
                            onClick = onSetReminderClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = appTonalButtonColors(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("set_care_reminder_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Bell,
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
                }
            }
        }

        if (onReadAloudClick != null || onShareClick != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onReadAloudClick != null) {
                    FilledTonalIconButton(
                        onClick = onReadAloudClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isReadingAloud) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isReadingAloud) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("diagnosis_read_aloud_button")
                    ) {
                        Icon(
                            imageVector = if (isReadingAloud) AppIcons.VolumeOff else AppIcons.Volume2,
                            contentDescription = if (isReadingAloud) {
                                strings.actionStopReading
                            } else {
                                strings.actionReadAloud
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (onShareClick != null) {
                    FilledTonalIconButton(
                        onClick = onShareClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("diagnosis_share_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Share,
                            contentDescription = strings.actionShareDiagnosis,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (scan.treatmentStartedAt != null) {
            val treatedColors = treatedBadgeColors()
            val formattedTime = formatTimestamp(scan.treatmentStartedAt.toDate(), language)
            Surface(
                color = treatedColors.container,
                shape = RoundedCornerShape(16.dp),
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
                        imageVector = AppIcons.CheckCircle,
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

private enum class BeforeAfterMode {
    ACTUAL_AFTER,
    EXPECTED_AFTER
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BeforeAfterRecoveryCard(
    scan: ScanRecord,
    followUpScan: ScanRecord?,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    beforeAfterState: BeforeAfterUiState = BeforeAfterUiState(),
    onSelectAfterPhotoUri: ((Uri) -> Unit)? = null,
    onRemoveAfterPhoto: (() -> Unit)? = null,
    onTakeFollowUpScan: (() -> Unit)? = null,
    onOpenFollowUpScan: ((ScanRecord) -> Unit)? = null,
    onReauthenticateClick: (() -> Unit)? = null,
    timelineScans: List<ScanRecord> = emptyList(),
    onOpenTimelineScan: ((ScanRecord) -> Unit)? = null,
    language: AppLanguage = AppLanguage.ENGLISH,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    aiImagePreviewEnabled: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedMode by rememberSaveable(scan.id) { mutableStateOf(BeforeAfterMode.ACTUAL_AFTER) }
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localMediaError by remember { mutableStateOf<String?>(null) }

    val beforeThumbRaw = scan.effectiveThumbBase64()
    val beforeFallbackBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmapForScan(scan.id)
            ?: ScanImageCodec.getCachedBitmap(scan.imageBase64)
            ?: ScanImageCodec.getCachedBitmap(beforeThumbRaw),
        key1 = scan.id,
        key2 = scan.imageBase64 ?: beforeThumbRaw
    ) {
        val loadedFull = onLoadFullPhoto?.invoke(scan)
        if (loadedFull != null) {
            value = loadedFull
        } else if (value == null && !scan.imageBase64.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
        } else if (value == null && !beforeThumbRaw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(beforeThumbRaw)
        }
    }
    val afterThumbRaw = followUpScan?.effectiveThumbBase64()
    val afterFallbackBitmap by produceState(
        initialValue = followUpScan?.let {
            ScanImageCodec.getCachedBitmapForScan(it.id)
                ?: ScanImageCodec.getCachedBitmap(it.imageBase64)
                ?: ScanImageCodec.getCachedBitmap(afterThumbRaw)
        },
        key1 = followUpScan?.id,
        key2 = followUpScan?.imageBase64 ?: afterThumbRaw
    ) {
        val fScan = followUpScan
        val loadedFull = if (fScan != null) onLoadFullPhoto?.invoke(fScan) else null
        if (loadedFull != null) {
            value = loadedFull
        } else {
            val raw = fScan?.imageBase64 ?: afterThumbRaw
            if (value == null && !raw.isNullOrBlank()) {
                value = ScanImageCodec.decodeFromBase64Async(raw)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localMediaError = null
            onSelectAfterPhotoUri?.invoke(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            localMediaError = null
            onSelectAfterPhotoUri?.invoke(uri)
        }
    }

    fun launchAfterCamera() {
        coroutineScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
                    val photoFile = File(scanDir, "after_photo_${System.currentTimeMillis()}.jpg")
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        photoFile
                    )
                }
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } catch (_: Exception) {
                localMediaError = strings.cameraUnavailable
            }
        }
    }

    val resolvedBeforeImage = beforeAfterState.originalImage ?: beforeFallbackBitmap?.asImageBitmap()
    val resolvedActualAfterImage = beforeAfterState.actualAfterImage
        ?: if (!beforeAfterState.hasRemovedAfter) afterFallbackBitmap?.asImageBitmap() else null
    val resolvedRecoveryPct = when {
        beforeAfterState.hasRemovedAfter && beforeAfterState.actualAfterImage == null -> null
        beforeAfterState.recoveryProbability != null -> beforeAfterState.recoveryProbability.coerceIn(0, 100)
        else -> (followUpScan?.recoveryProbability ?: scan.recoveryProbability)?.toInt()?.coerceIn(0, 100)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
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

            val effectiveMode = if (aiImagePreviewEnabled) selectedMode else BeforeAfterMode.ACTUAL_AFTER

            // Clear Mode Separation: Mode B (Actual After user follow-up) vs Mode A (Expected After AI, gated)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val actualSelected = effectiveMode == BeforeAfterMode.ACTUAL_AFTER
                FilterChip(
                    selected = actualSelected,
                    onClick = { selectedMode = BeforeAfterMode.ACTUAL_AFTER },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(actualSelected),
                    label = { Text(strings.beforeAfterModeActual) },
                    modifier = Modifier.testTag("before_after_mode_actual")
                )
                if (aiImagePreviewEnabled) {
                    val expectedSelected = effectiveMode == BeforeAfterMode.EXPECTED_AFTER
                    FilterChip(
                        selected = expectedSelected,
                        onClick = { selectedMode = BeforeAfterMode.EXPECTED_AFTER },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(expectedSelected),
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.Sparkles,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.beforeAfterModeExpected) },
                        modifier = Modifier.testTag("before_after_mode_expected")
                    )
                }
            }

            if (aiImagePreviewEnabled && effectiveMode == BeforeAfterMode.EXPECTED_AFTER) {
                if (beforeAfterState.isGeneratingExpected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = strings.loading,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (beforeAfterState.expectedAfterImage != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BeforeSlotColumn(
                            label = strings.beforeLabel,
                            beforeImage = resolvedBeforeImage,
                            cropIcon = cropIconFor(scan.cropEnum()),
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.beforeAfterModeExpected,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Image(
                                bitmap = beforeAfterState.expectedAfterImage,
                                contentDescription = strings.beforeAfterModeExpected,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(136.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("before_after_expected_spark_notice")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.beforeAfterExpectedUnavailableSpark,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { selectedMode = BeforeAfterMode.ACTUAL_AFTER },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(strings.beforeAfterModeActual)
                            }
                        }
                    }
                }
            } else {
                // Mode B: Actual After (Before Original vs After User Uploaded Follow-Up)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BeforeSlotColumn(
                        label = strings.beforeLabel,
                        beforeImage = resolvedBeforeImage,
                        cropIcon = cropIconFor(scan.cropEnum()),
                        modifier = Modifier.weight(1f)
                    )

                    key(resolvedActualAfterImage) {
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
                            if (resolvedActualAfterImage != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    border = appCardBorder(accent = true),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(136.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .then(
                                            if (followUpScan != null &&
                                                onOpenFollowUpScan != null &&
                                                beforeAfterState.actualAfterImage == null
                                            ) {
                                                Modifier.clickable { onOpenFollowUpScan(followUpScan) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("before_after_actual_image_box")
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Image(
                                            bitmap = resolvedActualAfterImage,
                                            contentDescription = strings.afterFollowUpLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (onRemoveAfterPhoto != null) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(50),
                                                border = appCardBorder(),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .minimumInteractiveComponentSize()
                                                    .clickable(onClick = onRemoveAfterPhoto)
                                                    .testTag("before_after_remove_photo_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = AppIcons.Close,
                                                        contentDescription = strings.beforeAfterRemovePhotoBtn,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = strings.beforeAfterRemovePhotoBtn,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                        if (followUpScan != null && beforeAfterState.actualAfterImage == null) {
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
                                }
                                if (followUpScan != null &&
                                    onOpenFollowUpScan != null &&
                                    beforeAfterState.actualAfterImage == null
                                ) {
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
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = appCardBorder(accent = true),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(136.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = onSelectAfterPhotoUri != null || onTakeFollowUpScan != null) {
                                            if (onSelectAfterPhotoUri != null) {
                                                showPhotoSourceSheet = true
                                            } else {
                                                onTakeFollowUpScan?.invoke()
                                            }
                                        }
                                        .testTag("before_after_add_photo_button")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Camera,
                                            contentDescription = strings.beforeAfterAddAfterHint,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = strings.beforeAfterAddPhotoBtn,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = strings.noFollowUpYetDesc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (beforeAfterState.isComparingActual) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("before_after_comparing_indicator")
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = strings.beforeAfterComparingLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                val activeError = beforeAfterState.errorMessage ?: localMediaError
                if (!activeError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("before_after_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (beforeAfterState.requiresReauth) {
                                    strings.authSessionExpiredDesc
                                } else {
                                    activeError
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (beforeAfterState.requiresReauth && onReauthenticateClick != null) {
                                Button(
                                    onClick = onReauthenticateClick,
                                    colors = appPrimaryButtonColors(),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("before_after_reauth_button")
                                ) {
                                    Text(strings.authReauthenticateBtn)
                                }
                            }
                        }
                    }
                }

                if (resolvedRecoveryPct != null) {
                    val healthyColors = statusHealthyColors()
                    val mildColors = statusMildColors()
                    val severeColors = statusSevereColors()
                    val barColor = when {
                        resolvedRecoveryPct >= 80 -> healthyColors.content
                        resolvedRecoveryPct >= 50 -> mildColors.content
                        else -> severeColors.content
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("recovery_percentage_ring"),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { resolvedRecoveryPct / 100f },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeWidth = 5.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    text = localizeDigits("$resolvedRecoveryPct%", language),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.recoveryProbabilityLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.recoveryEstimateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!beforeAfterState.comparisonSummary.isNullOrBlank()) {
                            Text(
                                text = beforeAfterState.comparisonSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (beforeAfterState.observedDifferences.isNotEmpty()) {
                            Text(
                                text = strings.beforeAfterDifferencesTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            beforeAfterState.observedDifferences.forEach { diff ->
                                Text(
                                    text = "• $diff",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            val timelineNodes = remember(scan, timelineScans) {
                RecoveryTimelineAnalyzer.buildTimelineChain(scan, timelineScans)
            }
            if (timelineNodes.size >= 2) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_timeline_strip")
                ) {
                    Text(
                        text = strings.recoveryTimelineTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(timelineNodes, key = { it.scan.id }) { node ->
                            val item = node.scan
                            val isActive = item.id == scan.id || item.id == followUpScan?.id
                            val locale = remember(language) {
                                if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.US
                            }
                            val shortDate = remember(item.createdAt, locale) {
                                item.createdAt?.toDate()?.let { date ->
                                    localizeDigits(SimpleDateFormat("dd MMM", locale).format(date), language)
                                } ?: "—"
                            }
                            val thumbRaw = item.effectiveThumbBase64()
                            val nodeThumb by produceState(
                                initialValue = ScanImageCodec.getCachedBitmapForScan(item.id)
                                    ?: ScanImageCodec.getCachedBitmap(thumbRaw),
                                key1 = item.id,
                                key2 = thumbRaw
                            ) {
                                if (value == null && !thumbRaw.isNullOrBlank()) {
                                    value = ScanImageCodec.decodeFromBase64Async(thumbRaw)
                                }
                            }
                            val trendLabel = when (node.trendVsPrevious) {
                                RecoveryTrend.BASELINE -> strings.timelineTrendBaseline
                                RecoveryTrend.IMPROVING -> strings.timelineTrendImproving
                                RecoveryTrend.SAME -> strings.timelineTrendSame
                                RecoveryTrend.WORSE -> strings.timelineTrendWorse
                            }
                            val trendColor = when (node.trendVsPrevious) {
                                RecoveryTrend.IMPROVING -> statusHealthyColors().content
                                RecoveryTrend.WORSE -> statusSevereColors().content
                                RecoveryTrend.BASELINE, RecoveryTrend.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    standardTonalSurfaceColor()
                                },
                                border = if (onOpenTimelineScan != null) {
                                    appCardBorder(accent = isActive)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .width(148.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (onOpenTimelineScan != null) {
                                            Modifier.clickable { onOpenTimelineScan(item) }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("timeline_node_${item.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (nodeThumb != null) {
                                        Image(
                                            bitmap = nodeThumb!!.asImageBitmap(),
                                            contentDescription = item.cropDisplayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(64.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = shortDate,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        val displayPct = node.smoothedRecoveryPct ?: item.recoveryProbability?.toInt()
                                        displayPct?.takeIf { it != resolvedRecoveryPct }?.let { pct ->
                                            Text(
                                                text = localizeDigits("$pct% · ${strings.recoveryEstimateLabel}", language),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    HealthStatusBadge(status = item.statusEnum(), strings = strings)
                                    val shownDelta = if (node.showTrendArrow) {
                                        node.smoothedDeltaRecoveryPct ?: node.deltaRecoveryPct
                                    } else {
                                        null
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (node.showTrendArrow && shownDelta != null && shownDelta != 0) {
                                            Icon(
                                                imageVector = if (shownDelta > 0) AppIcons.TrendingUp else AppIcons.TrendingDown,
                                                contentDescription = trendLabel,
                                                tint = trendColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                append(trendLabel)
                                                shownDelta?.let { delta ->
                                                    append(" (")
                                                    append(
                                                        localizeDigits(
                                                            String.format(strings.timelineDeltaFmt, delta),
                                                            language
                                                        )
                                                    )
                                                    append(")")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = trendColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onTakeFollowUpScan != null && scan.id.isNotBlank()) {
                OutlinedButton(
                    onClick = onTakeFollowUpScan,
                    shape = RoundedCornerShape(16.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("take_followup_scan_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Camera,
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

    if (showPhotoSourceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.beforeAfterChooseSourceTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = {
                        showPhotoSourceSheet = false
                        launchAfterCamera()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("before_after_take_photo_option")
                ) {
                    Icon(
                        imageVector = AppIcons.Camera,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.scanTakePhoto,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = {
                        showPhotoSourceSheet = false
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("before_after_gallery_option")
                ) {
                    Icon(
                        imageVector = AppIcons.Gallery,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.scanPickGallery,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BeforeSlotColumn(
    label: String,
    beforeImage: androidx.compose.ui.graphics.ImageBitmap?,
    cropIcon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        if (beforeImage != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = appCardBorder(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                Image(
                    bitmap = beforeImage,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = appCardBorder(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = cropIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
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
    existingReminder: CareReminder? = null,
    previousReminders: List<CareReminder> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (triggerAtEpochMs: Long, repeatRule: RepeatRule, customIntervalDays: Int?, note: String?) -> Unit
) {
    val defaultTriggerMs = remember(existingReminder?.id) {
        val existingMs = existingReminder?.triggerAtEpochMs
        if (existingMs != null && existingMs > System.currentTimeMillis() + 60_000L) {
            existingMs
        } else {
            presetMorningEpochMs(daysAhead = 1)
        }
    }
    var selectedTriggerMs by remember(existingReminder?.id) { mutableLongStateOf(defaultTriggerMs) }
    var selectedRepeat by remember(existingReminder?.id) {
        mutableStateOf(existingReminder?.repeatEnum() ?: RepeatRule.ONCE)
    }
    var customDaysInput by remember(existingReminder?.id) {
        mutableStateOf((existingReminder?.customIntervalDays ?: 2L).toString())
    }
    var noteInput by remember(existingReminder?.id) {
        mutableStateOf(existingReminder?.note.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var useKeyboardTimeInput by remember { mutableStateOf(false) }
    var timeSyncKey by remember(existingReminder?.id) { mutableIntStateOf(0) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val locale = remember(language) {
        if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    }
    val dateLabel = remember(selectedTriggerMs, locale) {
        SimpleDateFormat("EEE, dd MMM yyyy", locale).format(Date(selectedTriggerMs))
    }
    val timeLabel = remember(selectedTriggerMs, locale) {
        SimpleDateFormat("hh:mm a", locale).format(Date(selectedTriggerMs))
    }

    val isTodaySelected = remember(selectedTriggerMs) { isDaysFromToday(selectedTriggerMs, 0) }
    val isTomorrowSelected = remember(selectedTriggerMs) { isDaysFromToday(selectedTriggerMs, 1) }

    val distinctPrevious = remember(previousReminders, existingReminder?.id) {
        previousReminders
            .filter { it.id != existingReminder?.id }
            .distinctBy { "${it.cropDisplayName}|${it.repeatRule}|${it.note.orEmpty()}" }
            .take(5)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("alarm_reminder_setter_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with [X] close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Clock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingReminder != null) strings.reminderSetterEditHeader
                        else strings.reminderSetterHeader,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    val plantName = existingReminder?.let {
                        "${it.cropDisplayName} • ${it.diseaseName}"
                    } ?: "${scan.cropDisplayName} • ${scan.diseaseName}"
                    Text(
                        text = plantName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_close_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Large Alarm-Style Digital Time Display + Inline Clock TimePicker
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = appCardBorder(accent = true),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = { useKeyboardTimeInput = !useKeyboardTimeInput },
                            shape = RoundedCornerShape(14.dp),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reminder_pick_time_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Clock,
                                contentDescription = strings.reminderTimeLabel,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.reminderTimeLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    key(timeSyncKey, useKeyboardTimeInput) {
                        val initCal = remember(timeSyncKey, useKeyboardTimeInput) {
                            Calendar.getInstance().apply { timeInMillis = selectedTriggerMs }
                        }
                        val timePickerState = rememberTimePickerState(
                            initialHour = initCal.get(Calendar.HOUR_OF_DAY),
                            initialMinute = initCal.get(Calendar.MINUTE),
                            is24Hour = false
                        )
                        LaunchedEffect(timePickerState.hour, timePickerState.minute) {
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = selectedTriggerMs
                                set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                                set(Calendar.MINUTE, timePickerState.minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            if (merged.timeInMillis != selectedTriggerMs) {
                                selectedTriggerMs = merged.timeInMillis
                                validationError = null
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_inline_time_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (useKeyboardTimeInput) {
                                TimeInput(state = timePickerState)
                            } else {
                                TimePicker(state = timePickerState)
                            }
                        }
                    }
                }
            }

            // Date selector: Today / Tomorrow / Pick Date
            Text(
                text = strings.reminderDateLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = isTodaySelected,
                    onClick = {
                        selectedTriggerMs = applyDaysOffsetPreservingOrBumpingTime(
                            currentTriggerMs = selectedTriggerMs,
                            daysFromToday = 0
                        )
                        timeSyncKey++
                        validationError = null
                    },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(isTodaySelected),
                    label = { Text(strings.reminderDateToday) },
                    modifier = Modifier.testTag("reminder_date_today")
                )
                FilterChip(
                    selected = isTomorrowSelected,
                    onClick = {
                        selectedTriggerMs = applyDaysOffsetPreservingOrBumpingTime(
                            currentTriggerMs = selectedTriggerMs,
                            daysFromToday = 1
                        )
                        timeSyncKey++
                        validationError = null
                    },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(isTomorrowSelected),
                    label = { Text(strings.reminderDateTomorrow) },
                    modifier = Modifier.testTag("reminder_date_tomorrow")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reminder_pick_date_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Calendar,
                        contentDescription = strings.reminderDatePick,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (!isTodaySelected && !isTomorrowSelected) dateLabel else strings.reminderDatePick,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Repeat selector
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
                    val ruleSelected = selectedRepeat == rule
                    FilterChip(
                        selected = ruleSelected,
                        onClick = {
                            selectedRepeat = rule
                            validationError = null
                        },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(ruleSelected),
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
                        .testTag("reminder_custom_days_input")
                )
            }

            // Quick Presets (existing functionality preserved)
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
                        timeSyncKey++
                        validationError = null
                    },
                    colors = appAssistChipColors(),
                    border = appOutlinedButtonBorder(),
                    label = { Text(strings.reminderPresetTomorrowMorning) },
                    modifier = Modifier.testTag("reminder_preset_tomorrow")
                )
                AssistChip(
                    onClick = {
                        selectedTriggerMs = presetMorningEpochMs(daysAhead = 3)
                        timeSyncKey++
                        validationError = null
                    },
                    colors = appAssistChipColors(),
                    border = appOutlinedButtonBorder(),
                    label = { Text(strings.reminderPresetIn3Days) },
                    modifier = Modifier.testTag("reminder_preset_3days")
                )
                AssistChip(
                    onClick = {
                        selectedTriggerMs = presetMorningEpochMs(daysAhead = 7)
                        timeSyncKey++
                        validationError = null
                    },
                    colors = appAssistChipColors(),
                    border = appOutlinedButtonBorder(),
                    label = { Text(strings.reminderPresetIn1Week) },
                    modifier = Modifier.testTag("reminder_preset_1week")
                )
            }

            // Previous reminders quick reuse chips
            if (distinctPrevious.isNotEmpty()) {
                Text(
                    text = strings.reminderPreviousLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(distinctPrevious, key = { it.id }) { prev ->
                        val prevTime = remember(prev.triggerAtEpochMs, locale) {
                            SimpleDateFormat("hh:mm a", locale).format(Date(prev.triggerAtEpochMs))
                        }
                        val label = buildString {
                            append(prev.cropDisplayName)
                            append(" • ")
                            append(prevTime)
                        }
                        AssistChip(
                            onClick = {
                                val srcCal = Calendar.getInstance().apply {
                                    timeInMillis = prev.triggerAtEpochMs
                                }
                                val target = Calendar.getInstance().apply {
                                    timeInMillis = selectedTriggerMs
                                    set(Calendar.HOUR_OF_DAY, srcCal.get(Calendar.HOUR_OF_DAY))
                                    set(Calendar.MINUTE, srcCal.get(Calendar.MINUTE))
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                if (target.timeInMillis <= System.currentTimeMillis() + 60_000L) {
                                    target.add(Calendar.DAY_OF_YEAR, 1)
                                }
                                selectedTriggerMs = target.timeInMillis
                                selectedRepeat = prev.repeatEnum()
                                prev.customIntervalDays?.let { customDaysInput = it.toString() }
                                if (!prev.note.isNullOrBlank()) {
                                    noteInput = prev.note
                                }
                                timeSyncKey++
                                validationError = null
                            },
                            colors = appAssistChipColors(),
                            border = appOutlinedButtonBorder(),
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("reminder_previous_chip_${prev.id}")
                        )
                    }
                }
            }

            // Note input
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("reminder_cancel_button")
                ) {
                    Text(strings.cancel)
                }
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
                    shape = RoundedCornerShape(16.dp),
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 50.dp)
                        .testTag("reminder_save_button")
                ) {
                    Text(strings.reminderSaveButton)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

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
}

private fun isDaysFromToday(epochMs: Long, daysOffset: Int): Boolean {
    val targetCal = Calendar.getInstance().apply { timeInMillis = epochMs }
    val refCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysOffset) }
    return targetCal.get(Calendar.YEAR) == refCal.get(Calendar.YEAR) &&
        targetCal.get(Calendar.DAY_OF_YEAR) == refCal.get(Calendar.DAY_OF_YEAR)
}

private fun applyDaysOffsetPreservingOrBumpingTime(currentTriggerMs: Long, daysFromToday: Int): Long {
    val currentCal = Calendar.getInstance().apply { timeInMillis = currentTriggerMs }
    val targetCal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysFromToday)
        set(Calendar.HOUR_OF_DAY, currentCal.get(Calendar.HOUR_OF_DAY))
        set(Calendar.MINUTE, currentCal.get(Calendar.MINUTE))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val nowMs = System.currentTimeMillis()
    if (targetCal.timeInMillis > nowMs + 60_000L) {
        return targetCal.timeInMillis
    }
    return nowMs + 30 * 60_000L
}

private enum class HomeReminderBucket {
    TODAY,
    TOMORROW,
    LATER
}

private fun classifyReminderBucket(triggerAtEpochMs: Long, nowMs: Long): HomeReminderBucket {
    val endOfToday = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
    val endOfTomorrow = Calendar.getInstance().apply {
        timeInMillis = endOfToday
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
    return when {
        triggerAtEpochMs <= endOfToday -> HomeReminderBucket.TODAY
        triggerAtEpochMs <= endOfTomorrow -> HomeReminderBucket.TOMORROW
        else -> HomeReminderBucket.LATER
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeCareRemindersCard(
    reminders: List<CareReminder>,
    canScheduleExactAlarms: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    onDone: (String) -> Unit = {},
    onSnooze: (String) -> Unit = {},
    onDelete: (String) -> Unit = {},
    onOpenScan: (String) -> Unit = {},
    onRequestExactAlarmPermission: () -> Unit = {},
    onAddReminderClick: () -> Unit = {},
    onOpenReminderHub: () -> Unit = {}
) {
    val nowMs = remember(reminders) { System.currentTimeMillis() }
    val activeUpcoming = remember(reminders) {
        reminders
            .filter { it.statusEnum() != ReminderStatus.DONE }
            .sortedBy { it.triggerAtEpochMs }
    }
    val grouped = remember(activeUpcoming, nowMs) {
        activeUpcoming.groupBy { classifyReminderBucket(it.triggerAtEpochMs, nowMs) }
    }
    val mildColors = statusMildColors()

    // Standard surface level: tonal container, no outer border
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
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
                        imageVector = AppIcons.Bell,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.homeRemindersTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeUpcoming.isEmpty()) {
                        Text(
                            text = strings.homeRemindersCompactEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onAddReminderClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = appOutlinedButtonColors(),
                    border = actionCardBorder(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_add_reminder_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.homeRemindersAddBtn,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            if (!canScheduleExactAlarms && activeUpcoming.isNotEmpty()) {
                Surface(
                    color = mildColors.container,
                    shape = RoundedCornerShape(14.dp),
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
                            colors = appOutlinedButtonColors(),
                            border = actionCardBorder(),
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

            if (activeUpcoming.isNotEmpty()) {
                val orderedBuckets = listOf(
                    HomeReminderBucket.TODAY to (strings.homeRemindersGroupToday to "home_reminders_group_today"),
                    HomeReminderBucket.TOMORROW to (strings.homeRemindersGroupTomorrow to "home_reminders_group_tomorrow"),
                    HomeReminderBucket.LATER to (strings.homeRemindersGroupLater to "home_reminders_group_later")
                )
                orderedBuckets.forEach { (bucket, labelAndTag) ->
                    val bucketItems = grouped[bucket].orEmpty()
                    if (bucketItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = labelAndTag.first,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag(labelAndTag.second)
                            )
                            bucketItems.forEach { reminder ->
                                HomeCareReminderRow(
                                    reminder = reminder,
                                    isDueNow = reminder.triggerAtEpochMs <= nowMs,
                                    strings = strings,
                                    language = language,
                                    onOpenReminderHub = onOpenReminderHub
                                )
                            }
                        }
                    }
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
    onOpenReminderHub: () -> Unit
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
    val timeText = remember(reminder.triggerAtEpochMs, strings, language) {
        formatRelativeDateTime(reminder.triggerAtEpochMs, strings, language)
    }

    // Action surface level: outlined strictly because the row is tappable
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = actionCardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenReminderHub)
            .testTag("reminder_row_${reminder.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val bmp = thumbBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = reminder.cropDisplayName,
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
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Bell,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDueNow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (repeatRule != RepeatRule.ONCE) {
                        ReminderBadgePill(
                            text = repeatRule.label(strings, reminder.customIntervalDays?.toInt()),
                            bg = MaterialTheme.colorScheme.primaryContainer,
                            fg = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = AppIcons.Repeat
                        )
                    }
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
                }
            }

            Icon(
                imageVector = AppIcons.ArrowRight,
                contentDescription = strings.reminderHubIconDesc,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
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
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = strings.reminderPickerDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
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
                            imageVector = AppIcons.Bell,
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
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = appCardBorder(),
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
                                color = MaterialTheme.colorScheme.onSurface,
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
