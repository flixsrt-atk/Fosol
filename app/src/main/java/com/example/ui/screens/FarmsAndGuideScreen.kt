package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.FarmRecord
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.DiseaseGuideCard
import com.example.ui.components.NearbyPlaceRow
import com.example.ui.components.VoiceOutlinedTextField
import com.example.ui.components.cropIconFor
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openMapsCategorySearch
import com.example.ui.components.openMapsPin
import com.example.ui.viewmodel.UiState
import java.util.Date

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
    diseaseGuides: List<DiseaseGuideEntry> = AgronomyGuideCatalog.entries,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onScanCrop: (CropType) -> Unit = {},
    onOpenNearby: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Farms, 1 = Disease Guide
    var showFarmDialog by remember { mutableStateOf(false) }
    var editingFarm by remember { mutableStateOf<FarmRecord?>(null) }
    var guideSearchQuery by remember { mutableStateOf("") }
    var guideCropFilter by remember { mutableStateOf<CropType?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Segmented Switch Header
            item {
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
                item {
                    Button(
                        onClick = {
                            editingFarm = null
                            showFarmDialog = true
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = appPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("add_farm_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.farmAddButton,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                when (farmsState) {
                    UiState.Loading -> item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = farmsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (farmsState.data.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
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
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Farms,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = strings.farmEmptyTitle,
                                            style = MaterialTheme.typography.titleLarge,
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
                                FarmCard(
                                    farm = farm,
                                    strings = strings,
                                    onEdit = {
                                        editingFarm = farm
                                        showFarmDialog = true
                                    },
                                    onDelete = { onDeleteFarm(farm.id) }
                                )
                            }
                        }
                    }
                }

                item {
                    CachedNearbyAgroCard(
                        cachedNearby = cachedNearbyAgro,
                        strings = strings,
                        language = language,
                        onOpenNearby = onOpenNearby
                    )
                }
            } else {
                item {
                    Text(
                        text = strings.guideSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

                val q = guideSearchQuery.trim().lowercase()
                val filteredGuides = diseaseGuides.filter { entry ->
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

                if (filteredGuides.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            border = appCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.guideNoMatches,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(filteredGuides, key = { it.id }) { entry ->
                        DiseaseGuideCard(
                            entry = entry,
                            language = language,
                            strings = strings,
                            cachedNearbyAgro = cachedNearbyAgro,
                            onScanCrop = { onScanCrop(entry.cropType) }
                        )
                    }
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
            onSave = { name, location, crop, plots, notes ->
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
        )
    }
}

@Composable
private fun SegmentTabButton(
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FarmCard(
    farm: FarmRecord,
    strings: UiStrings,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${farm.cropEnum().label(strings)} • ${farm.plotCount} ${strings.farmPlotsUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = strings.farmDialogEditTitle
                        )
                    }
                    IconButton(onClick = onDelete) {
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
        }
    }
}



@Composable
private fun FarmEditorDialog(
    existing: FarmRecord?,
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, CropType, Int, String) -> Unit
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
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = if (existing == null) strings.farmDialogAddTitle else strings.farmDialogEditTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CropType.farmCropEntries) { crop ->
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
                    modifier = Modifier.fillMaxWidth()
                )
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        validationError = strings.farmNameRequiredError
                    } else {
                        val plots = (plotCountText.toIntOrNull() ?: 1).coerceIn(1, 100)
                        onSave(trimmed, location.trim(), primaryCrop, plots, notes.trim())
                    }
                },
                colors = appPrimaryButtonColors(),
                modifier = Modifier.testTag("farm_save_button")
            ) {
                Text(strings.farmSaveButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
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
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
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
                        border = appOutlinedButtonBorder()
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
                        border = appOutlinedButtonBorder()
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

            Button(
                onClick = onOpenNearby,
                shape = RoundedCornerShape(14.dp),
                colors = appPrimaryButtonColors(),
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
