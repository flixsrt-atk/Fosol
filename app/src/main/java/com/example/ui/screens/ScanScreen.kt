package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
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
import com.example.ui.components.SampledDrawableImage
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.cropIconFor
import com.example.ui.viewmodel.BeforeAfterUiState
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val farms = (farmsState as? UiState.Success)?.data.orEmpty()
    val selectedFarm = farms.firstOrNull { it.id == selectedFarmId }
    val varietyOptions = remember(selectedCrop) { CropVarietyCatalog.optionsFor(selectedCrop) }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var reminderTargetScan by remember { mutableStateOf<ScanRecord?>(null) }
    var offlineReminderQueuedState by remember { mutableStateOf<DiagnosisUiState.OfflineQueued?>(null) }
    var isDecodingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var mediaMessage by remember { mutableStateOf<String?>(null) }
    var showExtraInfo by remember { mutableStateOf(false) }
    var lastManualCrop by remember { mutableStateOf(CropType.RICE) }
    val isAutoLens = selectedCrop == CropType.AUTO
    val coroutineScope = rememberCoroutineScope()

    fun hasLocationPerm(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasNotifPerm(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    var locationGranted by remember { mutableStateOf(hasLocationPerm()) }
    var notificationGranted by remember { mutableStateOf(hasNotifPerm()) }
    var promptedNotifThisSession by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        locationGranted = result.values.any { it } || hasLocationPerm()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGranted = granted || hasNotifPerm()
    }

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
                                imageVector = Icons.Rounded.AutoAwesome,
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
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                icon = Icons.Rounded.CenterFocusStrong,
                                selected = isAutoLens,
                                onClick = { onSelectCrop(CropType.AUTO) },
                                tag = "scan_mode_auto_lens",
                                modifier = Modifier.weight(1f)
                            )
                            ScanModeTabButton(
                                label = strings.scanModeSelectCrop,
                                icon = Icons.Rounded.Grass,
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
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_auto_lens_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = strings.scanAutoLensCardTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = strings.scanAutoLensCardDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_auto_lens_offline_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = strings.scanAutoLensOfflineTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text(
                                        text = strings.scanAutoLensOfflineDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    OutlinedButton(
                                        onClick = { onSelectCrop(lastManualCrop) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(48.dp)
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
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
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
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedCrop.photoTip(strings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                                        FilterChip(
                                            selected = selectedVariety.isBlank(),
                                            onClick = { onUpdateVariety("") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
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
                                        FilterChip(
                                            selected = selectedVariety == label,
                                            onClick = {
                                                onUpdateVariety(if (selectedVariety == label) "" else label)
                                            },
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
                                        imageVector = if (showExtraInfo) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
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
                                FilterChip(
                                    selected = selectedFarmId == null,
                                    onClick = { onSelectFarm(null) },
                                    label = { Text(strings.scanNoFarmSelected) }
                                )
                            }
                            items(farms, key = { it.id }) { farm ->
                                FilterChip(
                                    selected = selectedFarmId == farm.id,
                                    onClick = { onSelectFarm(farm.id) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Landscape,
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

            // Nearby Location & Sync Alerts Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_location_alerts_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (locationGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = strings.locationStepTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (locationGranted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.locationActiveLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Text(
                                text = strings.locationPermissionPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.locationPermissionFallbackHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("scan_enable_location_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.locationPermissionEnableBtn,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            if (notificationGranted) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = strings.syncAlertsActiveBadge,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("scan_enable_notifications_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.enableSyncAlertsButton,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Step 3: Photo Frame + Capture Buttons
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(225.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                        .border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(20.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(22.dp)
                                    ) {
                                        SampledDrawableImage(
                                            resId = R.drawable.img_empty_scan,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            maxDimPx = 420,
                                            modifier = Modifier
                                                .size(110.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                        )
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
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .testTag("scan_take_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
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
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .testTag("scan_pick_gallery_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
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
                                            imageVector = Icons.Rounded.CloudOff,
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
                                        if (!isOnline &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !notificationGranted &&
                                            !promptedNotifThisSession
                                        ) {
                                            promptedNotifThisSession = true
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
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
                                            imageVector = Icons.Rounded.AutoAwesome,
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
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = strings.scanAnalyzingTitle,
                                    style = MaterialTheme.typography.titleMedium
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
                            onSelectSymptom = onRefineOfflineSymptom,
                            onAnswerQuestionnaire = onAnswerOfflineQuestion,
                            onApplySuggestedCrop = onApplyOfflineSuggestedCrop,
                            onSetCareReminder = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("scan_new_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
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
                        val liveScan = allScans.firstOrNull { it.id.isNotBlank() && it.id == diagnosisState.scan.id }
                            ?: diagnosisState.scan
                        val linkedFollowUp = liveScan.lastFollowUpScanId?.let { fId ->
                            allScans.firstOrNull { it.id == fId }
                        } ?: allScans.firstOrNull {
                            liveScan.id.isNotBlank() && it.parentScanId == liveScan.id
                        }
                        LaunchedEffect(liveScan.id, linkedFollowUp?.id) {
                            onSyncBeforeAfter(liveScan, linkedFollowUp)
                        }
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
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                reminderTargetScan = liveScan
                            },
                            onMarkTreatmentStarted = { onMarkTreatmentStarted(liveScan) },
                            onTakeFollowUpScan = {
                                capturedBitmap = null
                                onTakeFollowUpScan(liveScan)
                            },
                            onOpenFollowUpScan = onOpenHistoryScan
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                capturedBitmap = null
                                onResetScan()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("scan_new_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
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

    val reminderScan = reminderTargetScan
    if (reminderScan != null) {
        SetCareReminderDialog(
            scan = reminderScan,
            strings = strings,
            language = language,
            isOnline = isOnline,
            onDismiss = { reminderTargetScan = null },
            onConfirm = { triggerAtMs, repeatRule, customDays, note ->
                onScheduleReminder(reminderScan, triggerAtMs, repeatRule, customDays, note)
                reminderTargetScan = null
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
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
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
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
