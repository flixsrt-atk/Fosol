package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.data.offline.ScanImageCodec
import com.example.data.offline.SymptomAnswer
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appAssistChipColors
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.heroGradientColors
import com.example.ui.theme.offlineBannerColors
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import com.example.ui.viewmodel.FollowUpUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    strings: UiStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = appCardBorder(),
        tonalElevation = 0.dp,
        modifier = modifier.testTag("language_toggle_pill")
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LanguageOptionChip(
                label = strings.languagePillBn,
                selected = currentLanguage == AppLanguage.BANGLA,
                onClick = { onSelectLanguage(AppLanguage.BANGLA) },
                tag = "lang_option_bn"
            )
            LanguageOptionChip(
                label = strings.languagePillEn,
                selected = currentLanguage == AppLanguage.ENGLISH,
                onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                tag = "lang_option_en"
            )
        }
    }
}

@Composable
private fun LanguageOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
fun NetworkStatusPill(
    isOnline: Boolean,
    pendingCount: Int,
    isSyncing: Boolean,
    strings: UiStrings,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val healthyColors = statusHealthyColors()
    val offlineColors = offlineBannerColors()
    val bgColor = when {
        isSyncing -> MaterialTheme.colorScheme.secondaryContainer
        isOnline -> healthyColors.container
        else -> offlineColors.container
    }
    val fgColor = when {
        isSyncing -> MaterialTheme.colorScheme.onSecondaryContainer
        isOnline -> healthyColors.content
        else -> offlineColors.content
    }
    val icon = when {
        isSyncing -> AppIcons.Refresh
        isOnline -> AppIcons.CloudCheck
        else -> AppIcons.CloudOff
    }
    val fullLabel = buildString {
        append(if (isOnline) strings.networkOnlineBadge else strings.networkOfflineBadge)
        if (pendingCount > 0) {
            append(" • $pendingCount")
        }
    }
    val visibleLabel = if (compact) {
        if (pendingCount > 0) "$pendingCount" else ""
    } else {
        fullLabel
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.22f)),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("network_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (visibleLabel.isNotEmpty()) 5.dp else 0.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = fgColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = fullLabel,
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (visibleLabel.isNotEmpty()) {
                Text(
                    text = visibleLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ConnectivityStatusStrip(
    isOnline: Boolean,
    pendingCount: Int,
    isSyncing: Boolean,
    strings: UiStrings,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = !isOnline || isSyncing || pendingCount > 0
    AnimatedVisibility(visible = visible, modifier = modifier) {
        val offlineColors = offlineBannerColors()
        val bgColor = when {
            !isOnline -> offlineColors.container
            isSyncing -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        }
        val fgColor = when {
            !isOnline -> offlineColors.content
            isSyncing -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        }
        Surface(
            color = bgColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("connectivity_status_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isSyncing -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = fgColor
                        )
                    }
                    !isOnline -> {
                        Icon(
                            imageVector = AppIcons.CloudOff,
                            contentDescription = strings.networkOfflineBadge,
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = AppIcons.CloudQueue,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = when {
                        !isOnline && pendingCount > 0 ->
                            "${strings.statusBarOfflineMsg} ($pendingCount)"
                        !isOnline -> strings.statusBarOfflineMsg
                        isSyncing -> strings.pendingSyncInProgress
                        else -> String.format(strings.pendingSyncBannerTitle, pendingCount)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (isOnline && !isSyncing && pendingCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSyncNow)
                            .testTag("status_bar_sync_now")
                    ) {
                        Text(
                            text = strings.pendingSyncNowButton,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PendingSyncBanner(
    pendingCount: Int,
    isSyncing: Boolean,
    isOnline: Boolean,
    strings: UiStrings,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isOnline) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
        shape = RoundedCornerShape(18.dp),
        border = appCardBorder(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_sync_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSyncing) {
                            strings.pendingSyncInProgress
                        } else {
                            String.format(strings.pendingSyncBannerTitle, pendingCount)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.pendingSyncBannerSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isOnline && !isSyncing) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        shape = RoundedCornerShape(12.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier.testTag("pending_sync_now_button")
                    ) {
                        Text(strings.pendingSyncNowButton)
                    }
                }
            }
        }
    }
}

fun cropIconFor(cropType: CropType): ImageVector = when (cropType) {
    CropType.AUTO -> AppIcons.Sparkles
    CropType.RICE -> AppIcons.Leaf
    CropType.WHEAT -> AppIcons.Wheat
    CropType.POTATO -> AppIcons.Sprout
    CropType.CHILI -> AppIcons.Chili
    CropType.VEGETABLES -> AppIcons.Leaf
    CropType.JUTE -> AppIcons.Tree
    CropType.MANGO -> AppIcons.CitrusFruit
    CropType.BANANA -> AppIcons.Sprout
    CropType.FLOWER -> AppIcons.Flower
    CropType.OTHER -> AppIcons.Grid
}

fun VisualSymptomProfile.label(strings: UiStrings): String = when (this) {
    VisualSymptomProfile.DARK_SPOTS -> strings.symptomDarkSpots
    VisualSymptomProfile.YELLOWING -> strings.symptomYellowing
    VisualSymptomProfile.WHITE_MOLD -> strings.symptomWhiteMold
    VisualSymptomProfile.LEAF_CURL -> strings.symptomLeafCurl
}

@Composable
fun HealthStatusBadge(
    status: HealthStatus,
    strings: UiStrings,
    modifier: Modifier = Modifier
) {
    val healthyColors = statusHealthyColors()
    val mildColors = statusMildColors()
    val severeColors = statusSevereColors()
    val (bg, fg, icon) = when (status) {
        HealthStatus.HEALTHY -> Triple(healthyColors.container, healthyColors.content, AppIcons.CheckCircle)
        HealthStatus.MILD -> Triple(mildColors.container, mildColors.content, AppIcons.AlertTriangle)
        HealthStatus.SEVERE -> Triple(severeColors.container, severeColors.content, AppIcons.AlertCircle)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label(strings),
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = status.label(strings),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

fun localizeDigits(text: String, language: AppLanguage): String {
    if (language != AppLanguage.BANGLA) return text
    val out = StringBuilder(text.length)
    for (ch in text) {
        out.append(
            if (ch in '0'..'9') ('\u09E6'.code + (ch.code - '0'.code)).toChar() else ch
        )
    }
    return out.toString()
}

fun formatTimestamp(date: Date?, language: AppLanguage): String {
    if (date == null) return ""
    val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    val raw = SimpleDateFormat("dd MMM, hh:mm a", locale).format(date)
    return localizeDigits(raw, language)
}

fun formatRelativeDateTime(
    epochMs: Long,
    strings: UiStrings,
    language: AppLanguage,
    nowMs: Long = System.currentTimeMillis()
): String {
    val locale = if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    val targetCal = Calendar.getInstance().apply { timeInMillis = epochMs }
    val todayCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val tomorrowCal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
    }
    val isSameDay: (Calendar, Calendar) -> Boolean = { a, b ->
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
    val dayLabel = when {
        isSameDay(targetCal, todayCal) -> strings.reminderDateToday
        isSameDay(targetCal, tomorrowCal) -> strings.reminderDateTomorrow
        else -> SimpleDateFormat("dd MMM", locale).format(Date(epochMs))
    }
    val timeLabel = SimpleDateFormat("hh:mm a", locale).format(Date(epochMs))
    return localizeDigits("$dayLabel, $timeLabel", language)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflinePreliminaryCard(
    report: OfflinePreliminaryReport,
    cropType: CropType,
    farmName: String?,
    savedLocally: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onSelectSymptom: (VisualSymptomProfile) -> Unit,
    onAnswerQuestionnaire: (OfflineSymptomAnswers) -> Unit = {},
    onApplySuggestedCrop: (CropType) -> Unit = {},
    onSetCareReminder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val healthyColors = statusHealthyColors()
    val mildColors = statusMildColors()
    val severeColors = statusSevereColors()
    val isBn = language == AppLanguage.BANGLA

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (savedLocally) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_queued_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.offlineQueuedBadge,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Measured Color Ratio & Symptom Telemetry Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = appCardBorder(),
            elevation = appCardElevation(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = AppIcons.Flask,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = strings.offlineTriageTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append(cropType.label(strings))
                                    if (!report.cropVariety.isNullOrBlank()) {
                                        append(" • ")
                                        append(report.cropVariety)
                                    }
                                    if (!farmName.isNullOrBlank()) {
                                        append(" • ")
                                        append(farmName)
                                    }
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        color = if (report.confidencePercent >= 70) healthyColors.container else mildColors.container,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            (if (report.confidencePercent >= 70) healthyColors.content else mildColors.content).copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.testTag("offline_confidence_pill")
                    ) {
                        Text(
                            text = String.format(strings.offlineConfidenceFmt, report.confidencePercent),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = PlusJakartaFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (report.confidencePercent >= 70) healthyColors.content else mildColors.content,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (!report.farmerNotes.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = appCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = report.farmerNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.offlineMetricsTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.offlineTriageSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 3x2 Pale-Sage Metric Grid (inspired by minimalist botanical reference)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LeafMetricTile(
                            label = strings.offlineMetricGreen,
                            percent = report.greenHealthyPct,
                            accentColor = healthyColors.content,
                            modifier = Modifier.weight(1f)
                        )
                        LeafMetricTile(
                            label = strings.offlineMetricYellow,
                            percent = report.yellowChlorosisPct,
                            accentColor = mildColors.content,
                            modifier = Modifier.weight(1f)
                        )
                        LeafMetricTile(
                            label = strings.offlineMetricDark,
                            percent = report.darkLesionPct,
                            accentColor = severeColors.content,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LeafMetricTile(
                            label = strings.offlineMetricWhite,
                            percent = report.whiteMoldPct,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        LeafMetricTile(
                            label = strings.offlineMetricCurl,
                            percent = report.leafCurlScorePct,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        LeafMetricTile(
                            label = strings.offlineMetricWilting,
                            percent = report.wiltingRiskPct,
                            accentColor = mildColors.content,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (report.looksHealthy) {
                    Surface(
                        color = healthyColors.container,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = null,
                                tint = healthyColors.content,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.offlineHealthyLikelyBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = healthyColors.content,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (report.lowLightWarning) {
                    Surface(
                        color = mildColors.container,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.offlineLowLightHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = mildColors.content,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        if (cropType == CropType.AUTO) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.offlineAutoSwitchHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    val suggested = report.detectedCategorySuggestion
                    if (suggested != null) {
                        Button(
                            onClick = { onApplySuggestedCrop(suggested) },
                            shape = RoundedCornerShape(14.dp),
                            colors = appPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("offline_apply_suggested_crop_button")
                        ) {
                            Text(
                                text = "${String.format(strings.offlineAutoDetectedCropFmt, suggested.label(strings))} — ${strings.offlineDetectedCropApplyBtn}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        } else {
            if (report.isLowConfidence) {
                Surface(
                    color = severeColors.container,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, severeColors.content.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_low_confidence_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AlertTriangle,
                            contentDescription = null,
                            tint = severeColors.content,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.offlineLowConfidenceBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = severeColors.content
                        )
                    }
                }
            }

            val diagnosis = report.primaryDiagnosis
            val primary = report.primaryMatch
            if (diagnosis != null || primary != null) {
                val diseaseTitle = diagnosis?.let { if (isBn) it.diseaseNameBn else it.diseaseNameEn }
                    ?: primary!!.let { if (isBn) it.titleBn else it.titleEn }
                val sciName = diagnosis?.scientificName ?: primary?.scientificName.orEmpty()
                val status = diagnosis?.healthStatus ?: primary!!.severity
                val confidencePct = diagnosis?.confidencePercent ?: report.confidencePercent
                val possibleCause = diagnosis?.let { if (isBn) it.possibleCauseBn else it.possibleCauseEn }
                    ?: primary!!.resolvedPossibleCause(language)
                val symptoms = diagnosis?.let { if (isBn) it.symptomsBn else it.symptomsEn }
                    ?: primary!!.let { if (isBn) it.symptomsBn else it.symptomsEn }
                val actions = diagnosis?.let { if (isBn) it.immediateActionsBn else it.immediateActionsEn }
                    ?: primary!!.let { if (isBn) it.immediateActionsBn else it.immediateActionsEn }
                val prevention = diagnosis?.let { if (isBn) it.preventionTipsBn else it.preventionTipsEn }
                    ?: primary!!.resolvedPrevention(language)
                val alsoPossible = diagnosis?.let {
                    if (isBn) it.alternativeDiseasesBn else it.alternativeDiseasesEn
                }.orEmpty()

                val confColors = when {
                    confidencePct >= 70 -> healthyColors
                    confidencePct >= 45 -> mildColors
                    else -> severeColors
                }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = appCardBorder(accent = true),
                    elevation = appCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_primary_match_card")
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
                            Text(
                                text = strings.offlinePrimaryMatchTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = confColors.container,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("offline_primary_confidence_badge")
                                ) {
                                    Text(
                                        text = "$confidencePct%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = PlusJakartaFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = confColors.content,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                HealthStatusBadge(status = status, strings = strings)
                            }
                        }

                        Text(
                            text = diseaseTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("offline_primary_disease_name")
                        )

                        if (sciName.isNotBlank()) {
                            Text(
                                text = sciName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = PlusJakartaFontFamily),
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (possibleCause.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                border = appCardBorder(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_possible_cause_section")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.offlinePossibleCauseLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = possibleCause,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (symptoms.isNotBlank()) {
                            Text(
                                text = strings.resultSymptomsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = symptoms,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (actions.isNotEmpty()) {
                            Text(
                                text = strings.offlineImmediateActionsLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            actions.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (prevention.isNotBlank()) {
                            Text(
                                text = strings.resultPreventionTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = prevention,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (alsoPossible.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_also_possible_note")
                            ) {
                                Text(
                                    text = String.format(
                                        strings.offlineAlsoPossibleFmt,
                                        alsoPossible.joinToString(", ")
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (report.needsQuestionnaire || report.symptomAnswers.answeredCount > 0) {
                OfflineQuestionnaireCard(
                    answers = report.symptomAnswers,
                    strings = strings,
                    onUpdateAnswers = onAnswerQuestionnaire
                )
            }

            // Interactive Symptom Refinement
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = appCardBorder(),
                elevation = appCardElevation(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.offlineSymptomFilterLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VisualSymptomProfile.entries.forEach { profile ->
                            val selected = report.activeProfile == profile
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSymptom(profile) },
                                colors = appFilterChipColors(),
                                border = appFilterChipBorder(selected),
                                label = { Text(profile.label(strings)) },
                                modifier = Modifier.testTag("offline_symptom_${profile.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        if (onSetCareReminder != null) {
            Button(
                onClick = onSetCareReminder,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("offline_set_care_reminder_button")
            ) {
                Icon(
                    imageVector = AppIcons.Bell,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.offlineSetReminderBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Offline / Cached Nearby Agro Supply & DAE Agriculture Office Support
        val cachedLocation = cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
            ?: farmName?.takeIf { it.isNotBlank() }
            ?: strings.nearbyBangladeshAreaFallback
        val cachedPlaces = remember(cachedNearbyAgro) { cachedNearbyAgro?.placesList().orEmpty() }
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = appCardBorder(),
            elevation = appCardElevation(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_nearby_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.MapPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.nearbyCardTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${strings.nearbyLocationAreaLabel}: $cachedLocation",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = strings.nearbyDefaultAdvisoryFallback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (cachedPlaces.isNotEmpty()) {
                    cachedPlaces.take(4).forEach { raw ->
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
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val areaQuery = listOfNotNull(
                                "pesticide fertilizer agriculture shop",
                                cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                                    ?: farmName?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(
                                context,
                                areaQuery,
                                cachedNearbyAgro?.latitude,
                                cachedNearbyAgro?.longitude
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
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
                                cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                                    ?: farmName?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(
                                context,
                                daeQuery,
                                cachedNearbyAgro?.latitude,
                                cachedNearbyAgro?.longitude
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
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
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = AppIcons.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = strings.offlineWillAutoSyncNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfflineQuestionnaireCard(
    answers: OfflineSymptomAnswers,
    strings: UiStrings,
    onUpdateAnswers: (OfflineSymptomAnswers) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(accent = true),
        elevation = appCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_questionnaire_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.offlineQuestionnaireTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.offlineQuestionnaireSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            QuestionRow(
                question = strings.offlineQuestionYellowing,
                selected = answers.yellowing,
                strings = strings,
                tagPrefix = "q_yellowing",
                onSelect = { onUpdateAnswers(answers.copy(yellowing = it)) }
            )
            QuestionRow(
                question = strings.offlineQuestionDarkSpots,
                selected = answers.darkSpots,
                strings = strings,
                tagPrefix = "q_dark_spots",
                onSelect = { onUpdateAnswers(answers.copy(darkSpots = it)) }
            )
            QuestionRow(
                question = strings.offlineQuestionWhiteCoating,
                selected = answers.whiteCoating,
                strings = strings,
                tagPrefix = "q_white_coating",
                onSelect = { onUpdateAnswers(answers.copy(whiteCoating = it)) }
            )
            QuestionRow(
                question = strings.offlineQuestionLeafCurl,
                selected = answers.leafCurl,
                strings = strings,
                tagPrefix = "q_leaf_curl",
                onSelect = { onUpdateAnswers(answers.copy(leafCurl = it)) }
            )
            QuestionRow(
                question = strings.offlineQuestionWilting,
                selected = answers.wilting,
                strings = strings,
                tagPrefix = "q_wilting",
                onSelect = { onUpdateAnswers(answers.copy(wilting = it)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionRow(
    question: String,
    selected: SymptomAnswer,
    strings: UiStrings,
    tagPrefix: String,
    onSelect: (SymptomAnswer) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = question,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val options = listOf(
                SymptomAnswer.YES to strings.offlineAnswerYes,
                SymptomAnswer.NO to strings.offlineAnswerNo,
                SymptomAnswer.UNSURE to strings.offlineAnswerUnsure
            )
            options.forEach { (answer, label) ->
                val isChosen = selected == answer
                FilterChip(
                    selected = isChosen,
                    onClick = { onSelect(answer) },
                    colors = appFilterChipColors(),
                    border = appFilterChipBorder(isChosen),
                    label = { Text(label) },
                    modifier = Modifier.testTag("${tagPrefix}_${answer.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun LeafMetricTile(
    label: String,
    percent: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = appCardBorder(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlusJakartaFontFamily),
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiseaseGuideCard(
    entry: DiseaseGuideEntry,
    language: AppLanguage,
    strings: UiStrings,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onScanCrop: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BANGLA
    var showMoreDetails by remember(entry.id) { mutableStateOf(false) }
    val actions = remember(entry, language) {
        val explicit = if (isBn) entry.immediateActionsBn else entry.immediateActionsEn
        if (explicit.isNotEmpty()) {
            explicit
        } else {
            val raw = if (isBn) entry.controlBn else entry.controlEn
            raw.split(Regex("(?<=[।.!?])\\s+|[,;]\\s+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(raw) }
        }
    }
    val possibleCause = remember(entry, language) { entry.resolvedPossibleCause(language) }
    val prevention = remember(entry, language) { entry.resolvedPrevention(language) }
    val nearbyPlaces = remember(cachedNearbyAgro) { cachedNearbyAgro?.placesList().orEmpty() }
    val resolvedLocation = cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
        ?: strings.nearbyBangladeshAreaFallback
    val hasExtraDetails = possibleCause.isNotBlank() ||
        (prevention.isNotBlank() && prevention != (if (isBn) entry.controlBn else entry.controlEn))

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("guide_card_${entry.id}")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = cropIconFor(entry.cropType),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = buildString {
                            append(if (isBn) entry.cropLabelBn else entry.cropLabelEn)
                            val sub = if (isBn) entry.subCropLabelBn else entry.subCropLabelEn
                            if (sub.isNotBlank()) {
                                append(" • ")
                                append(sub)
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HealthStatusBadge(status = entry.severity, strings = strings)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isBn) entry.titleBn else entry.titleEn,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                if (entry.scientificName.isNotBlank()) {
                    Text(
                        text = entry.scientificName,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = PlusJakartaFontFamily),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "${strings.guideSymptomsLabel}: ${if (isBn) entry.symptomsBn else entry.symptomsEn}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.guideControlLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                actions.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (hasExtraDetails) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = appCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showMoreDetails = !showMoreDetails }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.guidePossibleCauseTitle} & ${strings.guidePreventionTitle}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (showMoreDetails) AppIcons.ChevronUp else AppIcons.ChevronDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = showMoreDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (possibleCause.isNotBlank()) {
                                    Text(
                                        text = "${strings.guidePossibleCauseTitle}: $possibleCause",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (prevention.isNotBlank() && prevention != (if (isBn) entry.controlBn else entry.controlEn)) {
                                    Text(
                                        text = "${strings.guidePreventionTitle}: $prevention",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Area / Nearby Agro & DAE Office Support right inside search results
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                border = appCardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guide_nearby_box_${entry.id}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.MapPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.nearbyCardTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${strings.nearbyLocationAreaLabel}: $resolvedLocation",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (nearbyPlaces.isNotEmpty()) {
                        nearbyPlaces.take(3).forEach { raw ->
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
                            text = strings.nearbyDefaultAdvisoryFallback,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val query = listOfNotNull(
                                    "pesticide fertilizer agriculture shop",
                                    cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                                ).joinToString(" near ")
                                openMapsCategorySearch(
                                    context,
                                    query,
                                    cachedNearbyAgro?.latitude,
                                    cachedNearbyAgro?.longitude
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier.heightIn(min = 48.dp)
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
                                val query = listOfNotNull(
                                    "Upazila Agriculture Office DAE",
                                    cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                                ).joinToString(" near ")
                                openMapsCategorySearch(
                                    context,
                                    query,
                                    cachedNearbyAgro?.latitude,
                                    cachedNearbyAgro?.longitude
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = appOutlinedButtonColors(),
                            border = appOutlinedButtonBorder(),
                            modifier = Modifier.heightIn(min = 48.dp)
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
            }

            if (onScanCrop != null) {
                Button(
                    onClick = onScanCrop,
                    shape = RoundedCornerShape(14.dp),
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("guide_scan_crop_${entry.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.Camera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.guideScanThisCropBtn,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosisDetailContent(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage,
    isOnline: Boolean = true,
    savedBadgeVisible: Boolean = false,
    agronomistNote: String = "",
    followUpState: FollowUpUiState = FollowUpUiState.Idle,
    onAskFollowUp: ((String) -> Unit)? = null,
    onSetReminderClick: (() -> Unit)? = null,
    onMarkTreatmentStarted: (() -> Unit)? = null,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    isTranslating: Boolean = false,
    activeReminder: CareReminder? = null,
    onReminderBarClick: (() -> Unit)? = null,
    onViewAllNearbyMapClick: (() -> Unit)? = null
) {
    val status = scan.statusEnum()
    var questionInput by remember { mutableStateOf("") }
    val savedPhotoBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(scan.imageBase64),
        key1 = scan.imageBase64
    ) {
        if (value == null && !scan.imageBase64.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(visible = isTranslating) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("translating_result_banner")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.translatingResultLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }

        if (savedBadgeVisible) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.scanSavedBadge,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        val photo = savedPhotoBitmap
        if (photo != null) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = appCardBorder(),
                elevation = appCardElevation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_saved_photo_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = photo.asImageBitmap(),
                        contentDescription = scan.cropDisplayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                    )
                    Surface(
                        color = Color(0xCC233619),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CloudCheck,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.scanPhotoSavedServerBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Solid Split Verdict Card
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HealthStatusBadge(status = status, strings = strings)
                        if (scan.confidencePercent > 0) {
                            Surface(
                                color = Color(0x36FFFFFF),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.44f))
                            ) {
                                Text(
                                    text = "${strings.resultConfidence}: ${scan.confidencePercent}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = PlusJakartaFontFamily),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(topStart = 32.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = scan.diseaseName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )

                            if (scan.scientificName.isNotBlank()) {
                                Text(
                                    text = scan.scientificName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = PlusJakartaFontFamily),
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = cropIconFor(scan.cropEnum()),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(scan.cropDisplayName)
                                        if (!scan.cropVariety.isNullOrBlank()) {
                                            append(" • ")
                                            append(scan.cropVariety)
                                        }
                                        if (!scan.farmName.isNullOrBlank()) {
                                            append(" • ")
                                            append(scan.farmName)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (!scan.farmerNotes.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    border = appCardBorder(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = scan.farmerNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Text(
                                text = scan.summary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (onReminderBarClick != null || onSetReminderClick != null) {
            ReminderBar(
                scanId = scan.id,
                activeReminder = activeReminder,
                strings = strings,
                language = language,
                onClick = { (onReminderBarClick ?: onSetReminderClick)?.invoke() }
            )
        }

        if (onSetReminderClick != null || onMarkTreatmentStarted != null || scan.treatmentStartedAt != null) {
            DiagnosisQuickActionsRow(
                scan = scan,
                strings = strings,
                language = language,
                onSetReminderClick = onSetReminderClick,
                onMarkTreatmentStarted = onMarkTreatmentStarted
            )
        }

        if (!scan.plantOverview.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = appCardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_plant_overview_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Flower,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.resultPlantOverviewTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = scan.plantOverview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (scan.immediateActions.isNotEmpty()) {
            GuidanceSectionCard(
                title = strings.resultActionsTitle,
                icon = AppIcons.MedicalBag,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                items = scan.immediateActions,
                numbered = true
            )
        }

        if (scan.symptoms.isNotEmpty()) {
            GuidanceSectionCard(
                title = strings.resultSymptomsTitle,
                icon = AppIcons.Leaf,
                containerColor = MaterialTheme.colorScheme.surface,
                items = scan.symptoms
            )
        }

        if (scan.preventionTips.isNotEmpty()) {
            GuidanceSectionCard(
                title = strings.resultPreventionTitle,
                icon = AppIcons.ShieldCheck,
                containerColor = MaterialTheme.colorScheme.surface,
                items = scan.preventionTips
            )
        }

        NearbySolutionsCard(
            scan = scan,
            strings = strings,
            cachedNearbyAgro = cachedNearbyAgro,
            onViewAllNearbyMapClick = onViewAllNearbyMapClick
        )

        // Agronomist referral & safety disclaimer
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(18.dp),
            border = appCardBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.AgroOffice,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.resultAgronomistTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = agronomistNote.ifBlank { strings.resultAgronomistDefault },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.resultDisclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Interactive Follow-Up AI Advisor
        if (onAskFollowUp != null) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = appCardBorder(),
                elevation = appCardElevation(),
                modifier = Modifier.fillMaxWidth()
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
                            imageVector = AppIcons.AgroOffice,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.resultAskFollowUpTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { onAskFollowUp(strings.resultQuickQ1) },
                            colors = appAssistChipColors(),
                            border = appOutlinedButtonBorder(),
                            label = { Text(strings.resultQuickQ1, style = MaterialTheme.typography.labelMedium) }
                        )
                        AssistChip(
                            onClick = { onAskFollowUp(strings.resultQuickQ2) },
                            colors = appAssistChipColors(),
                            border = appOutlinedButtonBorder(),
                            label = { Text(strings.resultQuickQ2, style = MaterialTheme.typography.labelMedium) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceOutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            language = language,
                            isOnline = isOnline,
                            strings = strings,
                            placeholderText = strings.resultAskPlaceholder,
                            singleLine = true,
                            maxLength = 240,
                            shape = RoundedCornerShape(16.dp),
                            testTagPrefix = "followup_input",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("followup_input")
                        )
                        IconButton(
                            onClick = {
                                if (questionInput.isNotBlank()) {
                                    onAskFollowUp(questionInput)
                                    questionInput = ""
                                }
                            },
                            enabled = questionInput.isNotBlank() && followUpState !is FollowUpUiState.Streaming,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("followup_send_button")
                        ) {
                            if (followUpState is FollowUpUiState.Streaming) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = AppIcons.Send,
                                    contentDescription = strings.resultSendQuestion,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = followUpState !is FollowUpUiState.Idle) {
                        when (followUpState) {
                            is FollowUpUiState.Streaming -> FollowUpAnswerBubble(
                                question = followUpState.question,
                                answer = followUpState.answer.ifBlank { strings.loading }
                            )
                            is FollowUpUiState.Done -> FollowUpAnswerBubble(
                                question = followUpState.question,
                                answer = followUpState.answer
                            )
                            is FollowUpUiState.Error -> Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = followUpState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            FollowUpUiState.Idle -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowUpAnswerBubble(question: String, answer: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = appCardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = question,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = answer,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun GuidanceSectionCard(
    title: String,
    icon: ImageVector,
    containerColor: Color,
    items: List<String>,
    numbered: Boolean = false
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            items.forEachIndexed { index, item ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (numbered) "${index + 1}" else "•",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbySolutionsCard(
    scan: ScanRecord,
    strings: UiStrings,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onViewAllNearbyMapClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val resolvedLocation = scan.locationLabel?.takeIf { it.isNotBlank() }
        ?: cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
        ?: scan.farmName?.takeIf { it.isNotBlank() }
        ?: strings.nearbyBangladeshAreaFallback
    val resolvedLat = scan.latitude ?: cachedNearbyAgro?.latitude
    val resolvedLon = scan.longitude ?: cachedNearbyAgro?.longitude
    val resolvedPlaces = remember(scan.nearbyAgroPlaces, cachedNearbyAgro) {
        scan.nearbyAgroPlaces.ifEmpty { cachedNearbyAgro?.placesList().orEmpty() }
    }
    val resolvedAdvisory = scan.nearbySummary?.takeIf { it.isNotBlank() }
        ?: strings.nearbyDefaultAdvisoryFallback

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
        elevation = appCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnosis_nearby_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.MapPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${strings.nearbyLocationAreaLabel}: $resolvedLocation",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                border = appCardBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.nearbyAdvisoryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = resolvedAdvisory,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Agro / Pesticide / Solution Suppliers Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Store,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.nearbyAgroSupplyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (resolvedPlaces.isNotEmpty()) {
                    resolvedPlaces.forEach { raw ->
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
                        text = strings.nearbyAgroNoneMapped,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val areaQuery = listOfNotNull(
                                "pesticide fertilizer agriculture shop",
                                scan.locationLabel?.takeIf { it.isNotBlank() }
                                    ?: cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(context, areaQuery, resolvedLat, resolvedLon)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("nearby_find_agro_maps")
                    ) {
                        Icon(
                            imageVector = AppIcons.Map,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.nearbyFindAgroMapsBtn, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            val daeQuery = listOfNotNull(
                                "Upazila Agriculture Office DAE",
                                scan.locationLabel?.takeIf { it.isNotBlank() }
                                    ?: cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
                            ).joinToString(" near ")
                            openMapsCategorySearch(context, daeQuery, resolvedLat, resolvedLon)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("nearby_find_dae_maps")
                    ) {
                        Icon(
                            imageVector = AppIcons.AgroOffice,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.nearbyFindDaeMapsBtn, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (onViewAllNearbyMapClick != null) {
                    Button(
                        onClick = onViewAllNearbyMapClick,
                        shape = RoundedCornerShape(16.dp),
                        colors = appPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("diagnosis_view_all_map_button")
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
    }
}

@Composable
internal fun NearbyPlaceRow(
    raw: String,
    icon: ImageVector,
    tint: Color,
    openInMapsLabel: String,
    onOpenMaps: (com.example.data.location.NearbyPlaceEntry) -> Unit
) {
    val entry = remember(raw) { NearbyLocatorService.parseNearbyPlaceEntry(raw) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = appCardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpenMaps(entry) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = entry.displayText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = AppIcons.ExternalLink,
                contentDescription = openInMapsLabel,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

internal fun openMapsPin(context: Context, label: String, lat: Double?, lon: Double?) {
    val uri = NearbyLocatorService.buildMapsSearchUri(label, lat, lon)
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

internal fun openMapsCategorySearch(context: Context, query: String, lat: Double?, lon: Double?) {
    val uri = NearbyLocatorService.buildCategorySearchUri(query, lat, lon)
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

