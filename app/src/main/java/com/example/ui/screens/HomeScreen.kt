package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.offline.ScanImageCodec
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.HealthStatusBadge
import com.example.ui.components.HomeCareRemindersCard
import com.example.ui.components.ReminderBar
import com.example.ui.components.cropIconFor
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.heroGradientColors
import com.example.ui.theme.statusMildColors
import com.example.ui.viewmodel.UiState
import java.util.Date

@Composable
fun HomeScreen(
    userName: String?,
    strings: UiStrings,
    language: AppLanguage,
    farmsState: UiState<List<FarmRecord>>,
    scansState: UiState<List<ScanRecord>>,
    isOnline: Boolean,
    pendingCount: Int,
    isSyncingPending: Boolean,
    onSyncPending: () -> Unit,
    onStartScan: (CropType) -> Unit,
    onOpenHistory: () -> Unit,
    onSelectScan: (ScanRecord) -> Unit,
    upcomingReminders: List<CareReminder> = emptyList(),
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    canScheduleExactAlarms: Boolean = true,
    onMarkReminderDone: (String) -> Unit = {},
    onSnoozeReminder: (String) -> Unit = {},
    onDeleteReminder: (String) -> Unit = {},
    onOpenReminderScan: (String) -> Unit = {},
    onRequestExactAlarmPermission: () -> Unit = {},
    onAddReminderClick: () -> Unit = {},
    onOpenNearby: () -> Unit = {},
    onOpenReminderHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val farms = (farmsState as? UiState.Success)?.data.orEmpty()
    val scans = (scansState as? UiState.Success)?.data.orEmpty()
    val healthyCount = scans.count { it.statusEnum() == HealthStatus.HEALTHY }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Editorial Welcome Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.homeGreeting,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: strings.homeFarmerFallback,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Crisp Split Hero Action Card
            item {
                val heroColors = heroGradientColors(MaterialTheme.colorScheme.primary)
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = appCardBorder(accent = true),
                    elevation = appCardElevation(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(colors = heroColors))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            drawCircle(
                                color = Color(0x28FFFFFF),
                                radius = h * 0.44f,
                                center = Offset(w * 0.89f, h * 0.14f)
                            )
                            drawCircle(
                                color = Color(0x1EFFFFFF),
                                radius = h * 0.30f,
                                center = Offset(w * 0.89f, h * 0.14f),
                                style = Stroke(width = 2.5f)
                            )
                            val arc1 = Path().apply {
                                moveTo(0f, h * 0.34f)
                                cubicTo(w * 0.34f, h * 0.18f, w * 0.68f, h * 0.44f, w, h * 0.24f)
                            }
                            drawPath(
                                path = arc1,
                                color = Color(0x28FFFFFF),
                                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                            )
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0x36FFFFFF),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Sparkles,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = strings.scanModeAutoLens,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0x2EFFFFFF),
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = AppIcons.Sprout,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(topStart = 28.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = strings.homeHeroTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.homeHeroSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Button(
                                        onClick = { onStartScan(CropType.AUTO) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = appPrimaryButtonColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("home_scan_cta_button")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Camera,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.homeScanCta,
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

            // Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeStatCard(
                        icon = AppIcons.FocusScan,
                        value = scans.size.toString(),
                        label = strings.homeStatsScans,
                        modifier = Modifier.weight(1f)
                    )
                    HomeStatCard(
                        icon = AppIcons.Farms,
                        value = farms.size.toString(),
                        label = strings.homeStatsFarms,
                        modifier = Modifier.weight(1f)
                    )
                    HomeStatCard(
                        icon = AppIcons.CheckCircle,
                        value = healthyCount.toString(),
                        label = strings.homeStatsHealthy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                HomeCareRemindersCard(
                    reminders = upcomingReminders,
                    canScheduleExactAlarms = canScheduleExactAlarms,
                    strings = strings,
                    language = language,
                    onDone = onMarkReminderDone,
                    onSnooze = onSnoozeReminder,
                    onDelete = onDeleteReminder,
                    onOpenScan = onOpenReminderScan,
                    onRequestExactAlarmPermission = onRequestExactAlarmPermission,
                    onAddReminderClick = onAddReminderClick
                )
            }

            // Dedicated Nearby Agro Services Entry Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = appCardBorder(accent = true),
                    elevation = appCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenNearby)
                        .testTag("home_nearby_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.MapPin,
                                contentDescription = strings.nearbyTopBarContentDesc,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.nearbyHomeCardTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.nearbyHomeCardSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onOpenNearby,
                            shape = RoundedCornerShape(14.dp),
                            colors = appPrimaryButtonColors(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .testTag("home_nearby_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.nearbyHomeCardCta,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Quick Crop Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.homeQuickCropsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(CropType.farmCropEntries) { crop ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = appCardBorder(),
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onStartScan(crop) }
                                    .testTag("quick_crop_${crop.wireName.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = cropIconFor(crop),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = crop.label(strings),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Scans Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.homeRecentTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (scans.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("home_see_all_button")
                        ) {
                            Text(
                                text = strings.homeSeeAll,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = AppIcons.ArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (scans.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = appCardBorder(),
                        elevation = appCardElevation(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.FocusScan,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.homeNoRecentTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.homeNoRecentDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(scans.take(3), key = { it.id.ifBlank { it.hashCode().toString() } }) { scan ->
                    RecentScanCard(
                        scan = scan,
                        strings = strings,
                        language = language,
                        activeReminder = activeRemindersByScanId[scan.id],
                        onClick = { onSelectScan(scan) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = PlusJakartaFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun RecentScanCard(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeReminder: CareReminder? = null,
    showReminderBar: Boolean = false,
    onReminderBarClick: (() -> Unit)? = null
) {
    val thumbBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(scan.imageBase64),
        key1 = scan.imageBase64
    ) {
        if (value == null && !scan.imageBase64.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
        }
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("scan_card_${scan.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = cropIconFor(scan.cropEnum()),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = scan.cropDisplayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                HealthStatusBadge(status = scan.statusEnum(), strings = strings)
            }
            if (showReminderBar && onReminderBarClick != null) {
                ReminderBar(
                    scanId = scan.id,
                    activeReminder = activeReminder,
                    strings = strings,
                    language = language,
                    onClick = onReminderBarClick
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = scan.diseaseName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = scan.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val thumb = thumbBitmap
                if (thumb != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = appCardBorder(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.size(78.dp)
                    ) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = scan.cropDisplayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            if (!showReminderBar && activeReminder != null) {
                val reminderColors = statusMildColors()
                val triggerLabel = remember(activeReminder.triggerAtEpochMs, language) {
                    formatTimestamp(Date(activeReminder.triggerAtEpochMs), language)
                }
                Surface(
                    color = reminderColors.container,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, reminderColors.content.copy(alpha = 0.22f)),
                    modifier = Modifier.testTag("scan_active_reminder_badge_${scan.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Bell,
                            contentDescription = null,
                            tint = reminderColors.content,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(strings.historyActiveReminderBadgeFmt, triggerLabel),
                            style = MaterialTheme.typography.labelSmall,
                            color = reminderColors.content,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            val dateText = formatTimestamp(scan.createdAt?.toDate(), language)
            val metaParts = listOfNotNull(
                scan.farmName?.takeIf { it.isNotBlank() },
                scan.locationLabel?.takeIf { it.isNotBlank() },
                dateText.takeIf { it.isNotBlank() }
            )
            if (metaParts.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!scan.locationLabel.isNullOrBlank()) {
                        Icon(
                            imageVector = AppIcons.MapPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
