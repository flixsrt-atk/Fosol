package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.firebase.ScanImageSource
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.CropVarietyCatalog
import com.example.data.model.FarmRecord
import com.example.data.model.FeedbackReason
import com.example.data.model.NearbyPlace
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.data.offline.ScanImageCodec
import com.example.data.offline.ScanPhotoDecodeResult
import com.example.data.repository.PlantCheckResult
import com.example.data.repository.RemoteConfigRepository
import com.example.data.units.LocalUnitSettings
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.AppSkeletonBox
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.GuidedCameraCaptureModal
import com.example.ui.components.OfflinePreliminaryCard
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.cropIconFor
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.DuplicateScanPrompt
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ScanScreen(
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    selectedCrop: CropType,
    selectedVariety: String,
    farmerNotes: String,
    selectedFarmId: String?,
    farmsState: UiState<List<FarmRecord>>,
    diagnosisState: DiagnosisUiState,
    followUpState: FollowUpUiState,
    onSelectCrop: (CropType) -> Unit,
    onUpdateVariety: (String) -> Unit,
    onUpdateFarmerNotes: (String) -> Unit,
    onSelectFarm: (String?) -> Unit,
    onAnalyzePhoto: (Bitmap, CropType, String?, String?, FarmRecord?) -> Unit,
    onRefineOfflineSymptom: (VisualSymptomProfile) -> Unit,
    onAskFollowUp: (ScanRecord, String) -> Unit,
    onResetScan: () -> Unit,
    modifier: Modifier = Modifier,
    followUpParentScan: ScanRecord? = null,
    allScans: List<ScanRecord> = emptyList(),
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    isTranslating: Boolean = false,
    onClearFollowUpParent: () -> Unit = {},
    onMarkTreatmentStarted: (ScanRecord) -> Unit = {},
    onScheduleReminder: (ScanRecord, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onAnswerOfflineQuestion: (OfflineSymptomAnswers) -> Unit = {},
    onApplyOfflineSuggestedCrop: (CropType) -> Unit = {},
    onScheduleOfflineReminder: (CropType, OfflinePreliminaryReport, String?, String?, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    allReminders: List<CareReminder> = emptyList(),
    onUpdateReminder: (String, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onOpenNearby: () -> Unit = {},
    onReauthenticateClick: () -> Unit = {},
    onSubmitFeedback: (ScanRecord, Boolean, FeedbackReason?) -> Unit = { _, _, _ -> },
    initialBitmap: Bitmap? = null,
    blurMin: Double = RemoteConfigRepository.DEFAULT_BLUR_MIN,
    dailyScanCount: Int = 0,
    dailyScanSoftCap: Int = RemoteConfigRepository.DEFAULT_DAILY_SCAN_SOFT_CAP,
    cameraRationaleShown: Boolean = true,
    onMarkCameraRationaleShown: () -> Unit = {},
    checkedActionStepsForScan: (String) -> Set<Int> = { emptySet() },
    onToggleActionStepDone: ((ScanRecord, Int) -> Unit)? = null,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    activePlansByScanId: Map<String, TreatmentPlan> = emptyMap(),
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    nearestOfficeWithPhone: NearbyPlace? = null,
    onStartTreatmentPlan: ((ScanRecord) -> Unit)? = null,
    onTogglePlanStep: ((String, String) -> Unit)? = null,
    onUpdatePlanCheckpoints: ((String, List<Int>, ScanRecord) -> Unit)? = null,
    onTakeFollowUpPhoto: ((ScanRecord) -> Unit)? = null,
    onOpenInGuide: ((String) -> Unit)? = null,
    onSubmitStructuredFeedback: ((ScanRecord, String, String?, String?, Boolean, FeedbackReason?) -> Unit)? = null,
    duplicateScanPrompt: DuplicateScanPrompt? = null,
    onViewDuplicateScan: ((DuplicateScanPrompt) -> Unit)? = null,
    onScanAnywayDuplicate: ((DuplicateScanPrompt) -> Unit)? = null,
    onDismissDuplicatePrompt: () -> Unit = {},
    onAnalyzePhotoWithSource: ((Bitmap, CropType, String?, String?, FarmRecord?, ScanImageSource) -> Unit)? = null,
    onRetrySaveDiagnosis: (() -> Unit)? = null,
    onCheckIsPlant: (suspend (Bitmap) -> PlantCheckResult)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val farms = (farmsState as? UiState.Success)?.data.orEmpty()
    val selectedFarm = farms.firstOrNull { it.id == selectedFarmId }
    val varietyOptions = remember(selectedCrop) { CropVarietyCatalog.optionsFor(selectedCrop) }

    var capturedBitmap by remember(initialBitmap) { mutableStateOf(initialBitmap) }
    var capturedImageSource by remember(initialBitmap) { mutableStateOf(ScanImageSource.UNKNOWN) }
    var photoSharpnessScore by remember(initialBitmap) { mutableStateOf<Double?>(null) }
    var reminderTargetPair by remember { mutableStateOf<Pair<ScanRecord, CareReminder?>?>(null) }
    var offlineReminderQueuedState by remember { mutableStateOf<DiagnosisUiState.OfflineQueued?>(null) }
    var isDecodingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var mediaMessage by remember { mutableStateOf<String?>(null) }
    var plantCheckStatus by remember { mutableStateOf(PlantCheckStatus.Idle) }
    var notPlantDetectedObject by remember { mutableStateOf<String?>(null) }
    var plantCheckTrigger by remember { mutableIntStateOf(0) }
    var showCameraRationaleDialog by remember { mutableStateOf(false) }
    var showGuidedCamera by remember { mutableStateOf(false) }
    var showOptionalDetails by remember {
        mutableStateOf(
            selectedFarmId != null || selectedVariety.isNotBlank() || farmerNotes.isNotBlank()
        )
    }
    var lastManualCrop by remember { mutableStateOf(CropType.RICE) }
    val isAutoLens = selectedCrop == CropType.AUTO
    val coroutineScope = rememberCoroutineScope()
    val followUpGhostBitmap by produceState<Bitmap?>(initialValue = null, followUpParentScan?.id) {
        value = followUpParentScan?.let { parent ->
            onLoadFullPhoto?.invoke(parent)
                ?: parent.effectiveThumbBase64()?.let { ScanImageCodec.decodeFromBase64Async(it) }
        }
    }

    suspend fun deletePendingCameraFile(uri: Uri?) {
        if (uri == null) return
        withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            uri.lastPathSegment?.let { name ->
                runCatching {
                    val candidate = File(File(context.cacheDir, "scans"), name)
                    if (candidate.exists()) candidate.delete()
                }
            }
        }
    }

    LaunchedEffect(capturedBitmap) {
        val bmp = capturedBitmap
        photoSharpnessScore = if (bmp == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                OfflineCropAnalyzer.computeSharpnessScore(bmp)
            }
        }
    }

    LaunchedEffect(capturedBitmap, plantCheckTrigger, onCheckIsPlant) {
        val bmp = capturedBitmap ?: return@LaunchedEffect
        val checker = onCheckIsPlant ?: return@LaunchedEffect
        if (plantCheckTrigger <= 0) return@LaunchedEffect
        if (diagnosisState is DiagnosisUiState.Success || diagnosisState is DiagnosisUiState.OfflineQueued) {
            return@LaunchedEffect
        }
        plantCheckStatus = PlantCheckStatus.Checking
        notPlantDetectedObject = null
        val result = checker(bmp)
        val isRejected = !result.isPlant && (!result.usedOnlineCheck || result.confidencePercent >= 65)
        if (isRejected) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            notPlantDetectedObject = result.detectedObject.takeIf { it.isNotBlank() }
            plantCheckStatus = PlantCheckStatus.NotPlant
            capturedBitmap = null
            val staleUri = pendingCameraUri
            pendingCameraUri = null
            deletePendingCameraFile(staleUri)
        } else {
            plantCheckStatus = PlantCheckStatus.Verified
        }
    }

    LaunchedEffect(diagnosisState) {
        if (diagnosisState is DiagnosisUiState.Success && diagnosisState.scan.isNonPlant()) {
            capturedBitmap = null
            plantCheckStatus = PlantCheckStatus.NotPlant
            notPlantDetectedObject = null
            val staleUri = pendingCameraUri
            pendingCameraUri = null
            deletePendingCameraFile(staleUri)
        }
    }

    LaunchedEffect(selectedCrop) {
        if (selectedCrop != CropType.AUTO) {
            lastManualCrop = selectedCrop
        }
    }

    fun loadPhotoAsync(uri: Uri, source: ScanImageSource) {
        isDecodingPhoto = true
        mediaMessage = null
        plantCheckStatus = PlantCheckStatus.Idle
        notPlantDetectedObject = null
        coroutineScope.launch {
            val result = ScanImageCodec.decodeScanBitmapFromUri(context, uri, maxDimPx = 1200)
            isDecodingPhoto = false
            when (result) {
                is ScanPhotoDecodeResult.Success -> {
                    capturedBitmap = result.bitmap
                    capturedImageSource = source
                    mediaMessage = null
                    plantCheckTrigger++
                    onResetScan()
                }
                is ScanPhotoDecodeResult.Failure -> {
                    mediaMessage = if (result.isOutOfMemory) {
                        strings.scanPhotoMemoryError
                    } else {
                        strings.scanPhotoLoadError
                    }
                }
            }
        }
    }

    val triggerAnalyze: (Bitmap) -> Unit = { targetBmp ->
        if (onAnalyzePhotoWithSource != null) {
            onAnalyzePhotoWithSource(
                targetBmp,
                selectedCrop,
                selectedVariety.takeIf { it.isNotBlank() },
                farmerNotes.takeIf { it.isNotBlank() },
                selectedFarm,
                capturedImageSource
            )
        } else {
            onAnalyzePhoto(
                targetBmp,
                selectedCrop,
                selectedVariety.takeIf { it.isNotBlank() },
                farmerNotes.takeIf { it.isNotBlank() },
                selectedFarm
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadPhotoAsync(uri, ScanImageSource.GALLERY)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            loadPhotoAsync(uri, ScanImageSource.CAMERA)
        }
    }

    fun launchCamera() {
        coroutineScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
                    val photoFile = File(scanDir, "crop_scan_${System.currentTimeMillis()}.jpg")
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        photoFile
                    )
                }
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } catch (_: Exception) {
                mediaMessage = strings.cameraUnavailable
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showGuidedCamera = true
        } else {
            launchCamera()
        }
    }

    fun openGuidedOrSystemCamera() {
        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCam) {
            showGuidedCamera = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("scan_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("scan_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Concise Header
            item {
                Text(
                    text = strings.scanHeaderTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 1b. Daily Scan Soft-Cap Advisory (Remote Config daily_scan_soft_cap)
            if (dailyScanSoftCap > 0 && dailyScanCount >= dailyScanSoftCap) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_daily_cap_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = String.format(
                                        strings.scanDailyCapWarningTitleFmt,
                                        dailyScanCount,
                                        dailyScanSoftCap
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = strings.scanDailyCapWarningDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // 2. Follow-Up Banner (only when doing a tracked recovery scan)
            if (followUpParentScan != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("followup_context_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Sparkles,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = strings.followUpBannerTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = String.format(
                                        strings.followUpBannerDescFmt,
                                        "${followUpParentScan.cropDisplayName} • ${followUpParentScan.diseaseName}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            TextButton(
                                onClick = onClearFollowUpParent,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("followup_banner_clear")
                            ) {
                                Text(strings.followUpBannerClear)
                            }
                        }
                    }
                }
            }

            // 3. Step 1: Crop & Detection Mode (AUTO default)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = standardTonalSurfaceColor(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_crop_section")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = actionCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ScanModeTabButton(
                                    label = strings.scanModeAutoLens,
                                    icon = AppIcons.FocusScan,
                                    selected = isAutoLens,
                                    onClick = { onSelectCrop(CropType.AUTO) },
                                    tag = "scan_mode_auto_lens",
                                    modifier = Modifier.weight(1f)
                                )
                                ScanModeTabButton(
                                    label = strings.scanModeSelectCrop,
                                    icon = AppIcons.Leaf,
                                    selected = !isAutoLens,
                                    onClick = {
                                        onSelectCrop(
                                            if (selectedCrop == CropType.AUTO) lastManualCrop else selectedCrop
                                        )
                                    },
                                    tag = "scan_mode_select_crop",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (isAutoLens) {
                            if (isOnline) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_auto_lens_card")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Sparkles,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = strings.scanAutoLensCardDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_auto_lens_offline_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.CloudOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = strings.scanAutoLensOfflineDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = { onSelectCrop(lastManualCrop) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("scan_switch_manual_button")
                                        ) {
                                            Text(
                                                text = strings.scanAutoLensSwitchManualBtn,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CropType.manualCropEntries) { crop ->
                                    val isSelected = crop == selectedCrop
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else standardTonalSurfaceColor(),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { onSelectCrop(crop) }
                                            .testTag("scan_crop_${crop.wireName.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = cropIconFor(crop),
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = crop.label(strings),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = selectedCrop.photoTip(strings),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 4. Step 2: Big Camera & Gallery Capture Card
            item {
                val bmp = capturedBitmap
                val hasReadyResult = diagnosisState is DiagnosisUiState.Success ||
                    diagnosisState is DiagnosisUiState.OfflineQueued

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = elevatedTonalSurfaceColor(),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_photo_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.scanPhotoPromptTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val handleTakePhotoClick: () -> Unit = {
                            if (!cameraRationaleShown) {
                                showCameraRationaleDialog = true
                            } else {
                                openGuidedOrSystemCamera()
                            }
                        }

                        if (isDecodingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(196.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (bmp != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = selectedCrop.label(strings),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("scan_photo_preview")
                                )
                                when (plantCheckStatus) {
                                    PlantCheckStatus.Checking -> {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                            tonalElevation = 2.dp,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp)
                                                .testTag("scan_plant_checking_badge")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = strings.scanCheckingPlantLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                    PlantCheckStatus.Verified -> {
                                        if (!hasReadyResult) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp)
                                                    .testTag("scan_plant_detected_badge")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = AppIcons.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = strings.scanPlantDetectedBadge,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        } else if (plantCheckStatus == PlantCheckStatus.NotPlant) {
                            val detected = notPlantDetectedObject
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_not_plant_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 14.dp, top = 18.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.AlertTriangle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(28.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (!detected.isNullOrBlank()) {
                                                    String.format(strings.scanNotPlantTitleDetectedFmt, detected)
                                                } else {
                                                    strings.scanNotPlantTitle
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Text(
                                                text = strings.scanNotPlantDescGeneric,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                plantCheckStatus = PlantCheckStatus.Idle
                                                notPlantDetectedObject = null
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("scan_not_plant_dismiss_button")
                                        ) {
                                            Text(
                                                text = strings.scanNotPlantDismissBtn,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                plantCheckStatus = PlantCheckStatus.Idle
                                                notPlantDetectedObject = null
                                                handleTakePhotoClick()
                                            },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ),
                                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("scan_not_plant_try_again_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.scanNotPlantTryAgainBtn,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val bracketColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(196.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = 1.2.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .testTag("scan_viewfinder_placeholder"),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val pad = 16.dp.toPx()
                                    val len = 24.dp.toPx()
                                    val stroke = 2.5.dp.toPx()
                                    val w = size.width
                                    val h = size.height
                                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad - len, pad), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + len), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + len, h - pad), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(pad, h - pad), Offset(pad, h - pad - len), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), stroke, StrokeCap.Round)
                                    drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), stroke, StrokeCap.Round)
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Surface(
                                        onClick = handleTakePhotoClick,
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .testTag("scan_viewfinder_icon_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = AppIcons.FocusScan,
                                                contentDescription = strings.scanTakePhoto,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = strings.scanPhotoPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Capture Buttons: Take Photo is filled primary ONLY when no photo is loaded yet;
                        // once a photo is ready, Analyze becomes the single filled CTA.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (bmp == null) {
                                Button(
                                    onClick = handleTakePhotoClick,
                                    shape = RoundedCornerShape(50),
                                    colors = appPrimaryButtonColors(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 54.dp)
                                        .testTag("scan_take_photo_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Camera,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.scanTakePhoto,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = handleTakePhotoClick,
                                    shape = RoundedCornerShape(50),
                                    colors = appOutlinedButtonColors(),
                                    border = appOutlinedButtonBorder(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("scan_take_photo_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Camera,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.scanTakePhoto,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = appOutlinedButtonColors(),
                                border = appOutlinedButtonBorder(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (bmp == null) 54.dp else 52.dp)
                                    .testTag("scan_pick_gallery_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.Gallery,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.scanPickGallery,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (mediaMessage != null) {
                            Text(
                                text = mediaMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (!isOnline) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_offline_notice")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = strings.scanOfflineNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        val isPhotoBlurry = bmp != null &&
                            photoSharpnessScore != null &&
                            (photoSharpnessScore ?: 1.0) < blurMin
                        if (isPhotoBlurry && !hasReadyResult && plantCheckStatus != PlantCheckStatus.Checking) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_blur_warning_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.AlertTriangle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = strings.scanBlurWarningTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = strings.scanBlurWarningDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        if (bmp != null && !hasReadyResult && diagnosisState !is DiagnosisUiState.Error) {
                            val isCheckingPlant = plantCheckStatus == PlantCheckStatus.Checking
                            Button(
                                onClick = { triggerAnalyze(bmp) },
                                enabled = diagnosisState !is DiagnosisUiState.Analyzing && !isCheckingPlant,
                                shape = RoundedCornerShape(50),
                                colors = appPrimaryButtonColors(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("scan_analyze_button")
                            ) {
                                if (diagnosisState is DiagnosisUiState.Analyzing || isCheckingPlant) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = if (isCheckingPlant) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (isCheckingPlant) {
                                            strings.scanCheckingPlantLabel
                                        } else {
                                            strings.scanAnalyzingTitle
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.Sparkles,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = when {
                                            isOnline && isAutoLens -> strings.scanAutoAnalyzeButton
                                            isOnline -> strings.scanAnalyzeButton
                                            else -> strings.scanAnalyzeOfflineButton
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Staged Analyzing with Skeletons OR Unified Error State
            when (diagnosisState) {
                DiagnosisUiState.Analyzing -> item {
                    var stageIdx by remember { mutableIntStateOf(if (reduceMotion) 1 else 0) }
                    LaunchedEffect(reduceMotion) {
                        if (!reduceMotion) {
                            stageIdx = 0
                            delay(1_100L)
                            stageIdx = 1
                            delay(1_400L)
                            stageIdx = 2
                        } else {
                            stageIdx = 1
                        }
                    }
                    val stageText = when (stageIdx) {
                        0 -> strings.scanStageCheckingQuality
                        1 -> strings.scanStageCheckingSpots
                        else -> strings.scanStageBuildingPlan
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scan_analyzing_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stageText,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.scanAnalyzingLeaveHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = standardTonalSurfaceColor(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scan_analyzing_skeleton")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppSkeletonBox(modifier = Modifier.fillMaxWidth(0.55f), height = 20.dp)
                                AppSkeletonBox(modifier = Modifier.fillMaxWidth(), height = 14.dp)
                                AppSkeletonBox(modifier = Modifier.fillMaxWidth(0.8f), height = 14.dp)
                            }
                        }
                    }
                }
                is DiagnosisUiState.Error -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (diagnosisState.requiresReauth) {
                                Text(
                                    text = strings.authSessionExpiredTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = strings.authSessionExpiredDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                Text(
                                    text = diagnosisState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            val bmp = capturedBitmap
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (diagnosisState.requiresReauth) {
                                    Button(
                                        onClick = onReauthenticateClick,
                                        colors = appPrimaryButtonColors(),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reauth_action_button")
                                    ) {
                                        Text(strings.authReauthenticateBtn)
                                    }
                                }
                                if (bmp != null) {
                                    if (diagnosisState.requiresReauth) {
                                        OutlinedButton(
                                            onClick = { triggerAnalyze(bmp) },
                                            colors = appOutlinedButtonColors(),
                                            border = appOutlinedButtonBorder(),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("scan_retry_button")
                                        ) {
                                            Text(strings.scanRetry)
                                        }
                                    } else {
                                        Button(
                                            onClick = { triggerAnalyze(bmp) },
                                            colors = appPrimaryButtonColors(),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("scan_retry_button")
                                        ) {
                                            Text(strings.scanRetry)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            // 6. Single Collapsible Optional Details Card (Farm + Variety + Farmer Notes)
            item {
                val summaryParts = remember(selectedFarm, selectedVariety, farmerNotes) {
                    listOfNotNull(
                        selectedFarm?.name?.takeIf { it.isNotBlank() },
                        selectedVariety.takeIf { it.isNotBlank() },
                        farmerNotes.takeIf { it.isNotBlank() }?.take(28)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = standardTonalSurfaceColor(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_optional_details_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showOptionalDetails = !showOptionalDetails }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("scan_optional_details_toggle")
                        ) {
                            Icon(
                                imageVector = AppIcons.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = strings.scanOptionalDetailsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (summaryParts.isNotEmpty()) {
                                        summaryParts.joinToString(" • ")
                                    } else {
                                        strings.scanOptionalDetailsEmpty
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (showOptionalDetails) AppIcons.ChevronUp else AppIcons.ChevronDown,
                                contentDescription = strings.scanOptionalDetailsTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = showOptionalDetails,
                            enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                            exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                if (farms.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = strings.scanOptionalFarmLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            item {
                                                val noFarmSelected = selectedFarmId == null
                                                FilterChip(
                                                    selected = noFarmSelected,
                                                    onClick = { onSelectFarm(null) },
                                                    colors = appFilterChipColors(),
                                                    border = appFilterChipBorder(noFarmSelected),
                                                    label = { Text(strings.scanNoFarmSelected) },
                                                    modifier = Modifier.testTag("scan_farm_chip_none")
                                                )
                                            }
                                            items(farms, key = { it.id }) { farm ->
                                                val farmSelected = selectedFarmId == farm.id
                                                FilterChip(
                                                    selected = farmSelected,
                                                    onClick = { onSelectFarm(farm.id) },
                                                    colors = appFilterChipColors(),
                                                    border = appFilterChipBorder(farmSelected),
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = AppIcons.Farms,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text(farm.name) },
                                                    modifier = Modifier.testTag("scan_farm_chip_${farm.id}")
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!isAutoLens) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = strings.scanVarietyLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            item {
                                                val autoSelected = selectedVariety.isBlank()
                                                FilterChip(
                                                    selected = autoSelected,
                                                    onClick = { onUpdateVariety("") },
                                                    colors = appFilterChipColors(),
                                                    border = appFilterChipBorder(autoSelected),
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = AppIcons.Sparkles,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text(strings.scanVarietyAutoDetect) },
                                                    modifier = Modifier.testTag("scan_variety_auto_detect")
                                                )
                                            }
                                            items(varietyOptions, key = { it.id }) { option ->
                                                val label = option.label(language)
                                                val varSelected = selectedVariety == label
                                                FilterChip(
                                                    selected = varSelected,
                                                    onClick = {
                                                        onUpdateVariety(if (selectedVariety == label) "" else label)
                                                    },
                                                    colors = appFilterChipColors(),
                                                    border = appFilterChipBorder(varSelected),
                                                    label = { Text(label) },
                                                    modifier = Modifier.testTag("scan_variety_${option.id}")
                                                )
                                            }
                                        }
                                        VoiceOutlinedTextField(
                                            value = selectedVariety,
                                            onValueChange = onUpdateVariety,
                                            language = language,
                                            isOnline = isOnline,
                                            strings = strings,
                                            labelText = strings.scanCustomVarietyLabel,
                                            placeholderText = strings.scanCustomVarietyHint,
                                            singleLine = true,
                                            maxLength = 100,
                                            shape = RoundedCornerShape(14.dp),
                                            testTagPrefix = "scan_custom_variety_input",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("scan_custom_variety_input")
                                        )
                                    }
                                }

                                VoiceOutlinedTextField(
                                    value = farmerNotes,
                                    onValueChange = onUpdateFarmerNotes,
                                    language = language,
                                    isOnline = isOnline,
                                    strings = strings,
                                    labelText = strings.scanFarmerNotesLabel,
                                    placeholderText = strings.scanFarmerNotesHint,
                                    singleLine = false,
                                    maxLines = 3,
                                    maxLength = 240,
                                    shape = RoundedCornerShape(14.dp),
                                    testTagPrefix = "scan_farmer_notes_input",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_farmer_notes_input")
                                )
                            }
                        }
                    }
                }
            }

            // 7. Results: Offline Rough Check OR Full Grounded Diagnosis
            when (diagnosisState) {
                is DiagnosisUiState.OfflineQueued -> {
                    item {
                        OfflinePreliminaryCard(
                            report = diagnosisState.report,
                            cropType = diagnosisState.cropType,
                            farmName = diagnosisState.farmName,
                            savedLocally = diagnosisState.savedLocally,
                            strings = strings,
                            language = language,
                            cachedNearbyAgro = cachedNearbyAgro,
                            onSelectSymptom = onRefineOfflineSymptom,
                            onAnswerQuestionnaire = onAnswerOfflineQuestion,
                            onApplySuggestedCrop = onApplyOfflineSuggestedCrop,
                            onSetCareReminder = {
                                offlineReminderQueuedState = diagnosisState
                            },
                            onRetakePhotoClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            forceShowResult = diagnosisState.isAutoFallbackFromOnline
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            shape = RoundedCornerShape(50),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("scan_new_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.scanNewScan)
                        }
                    }
                }
                is DiagnosisUiState.Success -> {
                    item {
                        val remoteMatch = allScans.firstOrNull { it.id.isNotBlank() && it.id == diagnosisState.scan.id }
                        val liveScan = if (remoteMatch == null) {
                            diagnosisState.scan
                        } else {
                            diagnosisState.scan.copy(
                                treatmentStartedAt = remoteMatch.treatmentStartedAt ?: diagnosisState.scan.treatmentStartedAt,
                                lastFollowUpScanId = remoteMatch.lastFollowUpScanId ?: diagnosisState.scan.lastFollowUpScanId,
                                recoveryProbability = remoteMatch.recoveryProbability ?: diagnosisState.scan.recoveryProbability,
                                feedbackHelpful = remoteMatch.feedbackHelpful ?: diagnosisState.scan.feedbackHelpful,
                                feedbackReason = remoteMatch.feedbackReason ?: diagnosisState.scan.feedbackReason,
                                feedbackAt = remoteMatch.feedbackAt ?: diagnosisState.scan.feedbackAt,
                                nearbyAgroPlaces = diagnosisState.scan.nearbyAgroPlaces.ifEmpty { remoteMatch.nearbyAgroPlaces },
                                locationLabel = diagnosisState.scan.locationLabel ?: remoteMatch.locationLabel
                            )
                        }
                        val liveActiveReminder = activeRemindersByScanId[liveScan.id]
                        val liveActivePlan = activePlansByScanId[liveScan.id]
                        DiagnosisDetailContent(
                            scan = liveScan,
                            strings = strings,
                            language = language,
                            isOnline = isOnline,
                            savedBadgeVisible = diagnosisState.savedToHistory,
                            agronomistNote = diagnosisState.agronomistNote,
                            followUpState = followUpState,
                            onAskFollowUp = { q -> onAskFollowUp(liveScan, q) },
                            onSetReminderClick = {
                                reminderTargetPair = liveScan to liveActiveReminder
                            },
                            onMarkTreatmentStarted = { onMarkTreatmentStarted(liveScan) },
                            cachedNearbyAgro = cachedNearbyAgro,
                            isTranslating = isTranslating,
                            activeReminder = liveActiveReminder,
                            onReminderBarClick = {
                                reminderTargetPair = liveScan to liveActiveReminder
                            },
                            onViewAllNearbyMapClick = onOpenNearby,
                            onRetakePhotoClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            onReauthenticateClick = onReauthenticateClick,
                            onSubmitFeedback = { helpful, reason ->
                                onSubmitFeedback(liveScan, helpful, reason)
                            },
                            checkedActionSteps = checkedActionStepsForScan(liveScan.id),
                            onToggleActionStepDone = onToggleActionStepDone?.let { cb ->
                                { stepIdx -> cb(liveScan, stepIdx) }
                            },
                            onLoadFullPhoto = onLoadFullPhoto,
                            activePlan = liveActivePlan,
                            localUnitSettings = localUnitSettings,
                            nearestOfficeWithPhone = nearestOfficeWithPhone,
                            onStartTreatmentPlan = onStartTreatmentPlan?.let { cb -> { cb(liveScan) } },
                            onTogglePlanStep = liveActivePlan?.let { plan ->
                                onTogglePlanStep?.let { cb -> { stepId -> cb(plan.id, stepId) } }
                            },
                            onUpdatePlanCheckpoints = liveActivePlan?.let { plan ->
                                onUpdatePlanCheckpoints?.let { cb -> { days -> cb(plan.id, days, liveScan) } }
                            },
                            onTakeFollowUpPhoto = {
                                if (onTakeFollowUpPhoto != null) {
                                    capturedBitmap = null
                                    onTakeFollowUpPhoto(liveScan)
                                } else {
                                    capturedBitmap = null
                                    onResetScan()
                                }
                            },
                            onOpenInGuide = onOpenInGuide,
                            onSubmitStructuredFeedback = onSubmitStructuredFeedback?.let { cb ->
                                { verdict, cropId, diseaseId, consent, reason ->
                                    cb(liveScan, verdict, cropId, diseaseId, consent, reason)
                                }
                            },
                            saveErrorMessage = diagnosisState.saveErrorMessage,
                            isRetryingSave = diagnosisState.isRetryingSave,
                            onRetrySaveClick = onRetrySaveDiagnosis
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            shape = RoundedCornerShape(50),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("scan_new_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.scanNewScan)
                        }
                    }
                }
                else -> Unit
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

    val offlineReminderTarget = offlineReminderQueuedState
    if (offlineReminderTarget != null) {
        val isBn = language == AppLanguage.BANGLA
        val primaryTitle = offlineReminderTarget.report.primaryMatch?.let {
            if (isBn) it.titleBn else it.titleEn
        } ?: offlineReminderTarget.cropType.label(strings)
        val previewScan = remember(offlineReminderTarget, language) {
            ScanRecord(
                id = offlineReminderTarget.pendingItemId?.let { "offline_$it" } ?: "",
                cropType = offlineReminderTarget.cropType.wireName,
                cropDisplayName = offlineReminderTarget.cropType.label(strings),
                diseaseName = primaryTitle,
                languageCode = language.code
            )
        }
        SetCareReminderDialog(
            scan = previewScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            previousReminders = allReminders,
            onDismiss = { offlineReminderQueuedState = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                onScheduleOfflineReminder(
                    offlineReminderTarget.cropType,
                    offlineReminderTarget.report,
                    offlineReminderTarget.farmName,
                    offlineReminderTarget.pendingItemId,
                    triggerAtMs,
                    repeatRule,
                    customDays,
                    note
                )
                offlineReminderQueuedState = null
            }
        )
    }

    if (showCameraRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showCameraRationaleDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = strings.permCameraTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.permCameraDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCameraRationaleDialog = false
                        onMarkCameraRationaleShown()
                        openGuidedOrSystemCamera()
                    },
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("camera_rationale_confirm_button")
                ) {
                    Text(strings.permAllowBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCameraRationaleDialog = false },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("camera_rationale_dismiss_button")
                ) {
                    Text(strings.permNotNowBtn)
                }
            },
            modifier = Modifier.testTag("scan_camera_rationale_dialog")
        )
    }

    if (duplicateScanPrompt != null) {
        AlertDialog(
            onDismissRequest = onDismissDuplicatePrompt,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = strings.duplicateScanTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.duplicateScanDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = standardTonalSurfaceColor(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = duplicateScanPrompt.matchedScan.cropDisplayName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = duplicateScanPrompt.matchedScan.diseaseName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onViewDuplicateScan?.invoke(duplicateScanPrompt) },
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("duplicate_scan_view_button")
                ) {
                    Text(strings.duplicateScanViewResultBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onScanAnywayDuplicate?.invoke(duplicateScanPrompt) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("duplicate_scan_anyway_button")
                ) {
                    Text(strings.duplicateScanAnywayBtn)
                }
            },
            modifier = Modifier.testTag("scan_duplicate_dialog")
        )
    }

    if (showGuidedCamera) {
        GuidedCameraCaptureModal(
            strings = strings,
            followUpGhostBitmap = followUpGhostBitmap,
            onCapturedUri = { uri ->
                showGuidedCamera = false
                loadPhotoAsync(uri, ScanImageSource.CAMERA)
            },
            onFallbackSystemCamera = {
                showGuidedCamera = false
                launchCamera()
            },
            onDismiss = { showGuidedCamera = false }
        )
    }
}

private enum class PlantCheckStatus {
    Idle,
    Checking,
    Verified,
    NotPlant
}

@Composable
private fun ScanModeTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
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
