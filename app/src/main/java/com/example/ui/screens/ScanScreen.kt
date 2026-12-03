package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.CropVarietyCatalog
import com.example.data.model.FarmRecord
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.OfflinePreliminaryCard
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.cropIconFor
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.viewmodel.BeforeAfterUiState
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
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
    followUpParentScan: ScanRecord? = null,
    allScans: List<ScanRecord> = emptyList(),
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    isTranslating: Boolean = false,
    onClearFollowUpParent: () -> Unit = {},
    onMarkTreatmentStarted: (ScanRecord) -> Unit = {},
    onScheduleReminder: (ScanRecord, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onTakeFollowUpScan: (ScanRecord) -> Unit = {},
    onOpenHistoryScan: (ScanRecord) -> Unit = {},
    onAnswerOfflineQuestion: (OfflineSymptomAnswers) -> Unit = {},
    onApplyOfflineSuggestedCrop: (CropType) -> Unit = {},
    onScheduleOfflineReminder: (CropType, OfflinePreliminaryReport, String?, String?, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    beforeAfterState: BeforeAfterUiState = BeforeAfterUiState(),
    onSyncBeforeAfter: (ScanRecord?, ScanRecord?) -> Unit = { _, _ -> },
    onSelectAfterPhotoUri: (ScanRecord, Uri) -> Unit = { _, _ -> },
    onRemoveAfterPhoto: (ScanRecord) -> Unit = {},
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    allReminders: List<CareReminder> = emptyList(),
    onUpdateReminder: (String, Long, RepeatRule, Int?, String?) -> Unit = { _, _, _, _, _ -> },
    onOpenNearby: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val farms = (farmsState as? UiState.Success)?.data.orEmpty()
    val selectedFarm = farms.firstOrNull { it.id == selectedFarmId }
    val varietyOptions = remember(selectedCrop) { CropVarietyCatalog.optionsFor(selectedCrop) }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var reminderTargetPair by remember { mutableStateOf<Pair<ScanRecord, CareReminder?>?>(null) }
    var offlineReminderQueuedState by remember { mutableStateOf<DiagnosisUiState.OfflineQueued?>(null) }
    var isDecodingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var mediaMessage by remember { mutableStateOf<String?>(null) }
    var showExtraInfo by remember { mutableStateOf(false) }
    var lastManualCrop by remember { mutableStateOf(CropType.RICE) }
    val isAutoLens = selectedCrop == CropType.AUTO
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedCrop) {
        if (selectedCrop != CropType.AUTO) {
            lastManualCrop = selectedCrop
        }
    }

    fun loadPhotoAsync(uri: Uri) {
        isDecodingPhoto = true
        mediaMessage = null
        coroutineScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                decodeBitmapFromUri(context, uri)
            }
            isDecodingPhoto = false
            if (bmp != null) {
                capturedBitmap = bmp
                mediaMessage = null
                onResetScan()
            } else {
                mediaMessage = strings.errorGeneric
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadPhotoAsync(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            loadPhotoAsync(uri)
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = strings.scanHeaderTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (followUpParentScan != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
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
                                modifier = Modifier.testTag("followup_banner_clear")
                            ) {
                                Text(strings.followUpBannerClear)
                            }
                        }
                    }
                }
            }

            // Mode Selector: Auto (AI Lens) vs. Manual Crop Select
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = appCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(5.dp),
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
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                                border = appCardBorder(accent = true),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_auto_lens_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Sparkles,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.scanAutoLensCardTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.scanAutoLensCardDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_auto_lens_offline_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.scanAutoLensOfflineTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = strings.scanAutoLensOfflineDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    TextButton(
                                        onClick = { onSelectCrop(lastManualCrop) },
                                        modifier = Modifier.testTag("scan_switch_manual_button")
                                    ) {
                                        Text(
                                            text = strings.scanAutoLensSwitchManualBtn,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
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
                            shape = RoundedCornerShape(16.dp),
                            testTagPrefix = "scan_farmer_notes_input",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scan_farmer_notes_input")
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = strings.scanStep1Crop,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(CropType.manualCropEntries) { crop ->
                                    val isSelected = crop == selectedCrop
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline
                                        ),
                                        tonalElevation = 0.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onSelectCrop(crop) }
                                            .testTag("scan_crop_${crop.wireName.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = cropIconFor(crop),
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = crop.label(strings),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 4.dp)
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

                            // Crop Variety / Auto-detect & Voice-Enabled Additional Info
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

                                TextButton(
                                    onClick = { showExtraInfo = !showExtraInfo },
                                    modifier = Modifier.testTag("scan_extra_info_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (showExtraInfo) AppIcons.ChevronUp else AppIcons.ChevronDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.scanExtraInfoToggle,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                AnimatedVisibility(visible = showExtraInfo) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                }
            }

            // Step 2: Optional Farm Selector
            if (farms.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.scanStep2Farm,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                val noFarmSelected = selectedFarmId == null
                                FilterChip(
                                    selected = noFarmSelected,
                                    onClick = { onSelectFarm(null) },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(noFarmSelected),
                                    label = { Text(strings.scanNoFarmSelected) }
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
                                    label = { Text(farm.name) }
                                )
                            }
                        }
                    }
                }
            }

            // Step 3: Photo Frame + Capture Buttons (permission card removed; handled on first login)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.scanStep3Photo,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = appCardBorder(accent = true),
                        elevation = appCardElevation(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            val bmp = capturedBitmap
                            if (isDecodingPhoto) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(225.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = selectedCrop.label(strings),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(250.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                )
                            } else {
                                val bracketColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .border(
                                            width = 1.4.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(20.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val pad = 18.dp.toPx()
                                        val len = 26.dp.toPx()
                                        val stroke = 2.5.dp.toPx()
                                        val w = size.width
                                        val h = size.height
                                        // Top-left bracket
                                        drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Round)
                                        drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), stroke, StrokeCap.Round)
                                        // Top-right bracket
                                        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad - len, pad), stroke, StrokeCap.Round)
                                        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + len), stroke, StrokeCap.Round)
                                        // Bottom-left bracket
                                        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + len, h - pad), stroke, StrokeCap.Round)
                                        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad, h - pad - len), stroke, StrokeCap.Round)
                                        // Bottom-right bracket
                                        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), stroke, StrokeCap.Round)
                                        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), stroke, StrokeCap.Round)
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(28.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.FocusScan,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(30.dp)
                                            )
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { launchCamera() },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = appOutlinedButtonColors(),
                                    border = appOutlinedButtonBorder(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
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
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        galleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = appOutlinedButtonColors(),
                                    border = appOutlinedButtonBorder(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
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
                                        maxLines = 1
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
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_offline_notice")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.CloudOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = strings.scanOfflineNotice,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            if (bmp != null &&
                                diagnosisState !is DiagnosisUiState.Success &&
                                diagnosisState !is DiagnosisUiState.OfflineQueued
                            ) {
                                Button(
                                    onClick = {
                                        onAnalyzePhoto(
                                            bmp,
                                            selectedCrop,
                                            selectedVariety.takeIf { it.isNotBlank() },
                                            farmerNotes.takeIf { it.isNotBlank() },
                                            selectedFarm
                                        )
                                    },
                                    enabled = diagnosisState !is DiagnosisUiState.Analyzing,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = appPrimaryButtonColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(62.dp)
                                        .testTag("scan_analyze_button")
                                ) {
                                    if (diagnosisState is DiagnosisUiState.Analyzing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = strings.scanAnalyzingTitle,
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
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Analysis Progress / Error / Results
            when (diagnosisState) {
                DiagnosisUiState.Idle -> Unit
                DiagnosisUiState.Analyzing -> item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = appCardBorder(accent = true),
                        elevation = appCardElevation(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = strings.scanAnalyzingTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.scanAnalyzingSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is DiagnosisUiState.Error -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = diagnosisState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            val bmp = capturedBitmap
                            if (bmp != null) {
                                Button(
                                    onClick = {
                                        onAnalyzePhoto(
                                            bmp,
                                            selectedCrop,
                                            selectedVariety.takeIf { it.isNotBlank() },
                                            farmerNotes.takeIf { it.isNotBlank() },
                                            selectedFarm
                                        )
                                    },
                                    colors = appPrimaryButtonColors(),
                                    modifier = Modifier.testTag("scan_retry_button")
                                ) {
                                    Text(strings.scanRetry)
                                }
                            }
                        }
                    }
                }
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
                            }
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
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
                                nearbyAgroPlaces = diagnosisState.scan.nearbyAgroPlaces.ifEmpty { remoteMatch.nearbyAgroPlaces },
                                locationLabel = diagnosisState.scan.locationLabel ?: remoteMatch.locationLabel
                            )
                        }
                        val linkedFollowUp = liveScan.lastFollowUpScanId?.let { fId ->
                            allScans.firstOrNull { it.id == fId }
                        } ?: allScans.firstOrNull {
                            liveScan.id.isNotBlank() && it.parentScanId == liveScan.id
                        }
                        LaunchedEffect(liveScan.id, linkedFollowUp?.id) {
                            onSyncBeforeAfter(liveScan, linkedFollowUp)
                        }
                        val liveActiveReminder = activeRemindersByScanId[liveScan.id]
                        DiagnosisDetailContent(
                            scan = liveScan,
                            strings = strings,
                            language = language,
                            isOnline = isOnline,
                            savedBadgeVisible = diagnosisState.savedToHistory,
                            agronomistNote = diagnosisState.agronomistNote,
                            followUpState = followUpState,
                            onAskFollowUp = { q -> onAskFollowUp(liveScan, q) },
                            followUpScan = linkedFollowUp,
                            beforeAfterState = beforeAfterState,
                            onSelectAfterPhotoUri = { uri -> onSelectAfterPhotoUri(liveScan, uri) },
                            onRemoveAfterPhoto = { onRemoveAfterPhoto(liveScan) },
                            onSetReminderClick = {
                                reminderTargetPair = liveScan to liveActiveReminder
                            },
                            onMarkTreatmentStarted = { onMarkTreatmentStarted(liveScan) },
                            onTakeFollowUpScan = {
                                capturedBitmap = null
                                onTakeFollowUpScan(liveScan)
                            },
                            onOpenFollowUpScan = onOpenHistoryScan,
                            cachedNearbyAgro = cachedNearbyAgro,
                            isTranslating = isTranslating,
                            activeReminder = liveActiveReminder,
                            onReminderBarClick = {
                                reminderTargetPair = liveScan to liveActiveReminder
                            },
                            onViewAllNearbyMapClick = onOpenNearby
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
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
}

@Composable
private fun ScanModeTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, options)
            val maxDim = maxOf(options.outWidth, options.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }
            context.contentResolver.openInputStream(uri)?.use { decodeStream ->
                BitmapFactory.decodeStream(
                    decodeStream,
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )
            }
        }
    } catch (_: Exception) {
        null
    }
}
