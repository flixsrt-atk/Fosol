package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.HealthStatus
import com.example.data.model.VisualSymptomProfile
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    strings: UiStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = standardTonalSurfaceColor()
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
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
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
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
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false
) {
    val bgColor = when {
        isSyncing -> MaterialTheme.colorScheme.secondaryContainer
        isOnline -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fgColor = when {
        isSyncing -> MaterialTheme.colorScheme.onSecondaryContainer
        isOnline -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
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
        modifier = modifier
            .heightIn(min = 36.dp)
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
        val bgColor = when {
            !isOnline -> MaterialTheme.colorScheme.secondaryContainer
            isSyncing -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        }
        val fgColor = when {
            !isOnline -> MaterialTheme.colorScheme.onSecondaryContainer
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
                        shape = RoundedCornerShape(50),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pending_sync_now_button")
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
    val icon = when (status) {
        HealthStatus.HEALTHY -> AppIcons.CheckCircle
        HealthStatus.MILD -> AppIcons.AlertTriangle
        HealthStatus.SEVERE -> AppIcons.AlertCircle
    }
    val bg = MaterialTheme.colorScheme.secondaryContainer
    val fg = MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label(strings),
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = status.label(strings),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CropScanActionCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "home_scan_hero_card",
    buttonTestTag: String = "home_scan_cta_button"
) {
    Surface(
        onClick = onStartScan,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
            val useStackedLayout = maxWidth < 480.dp || fontScale >= 1.15f

            if (useStackedLayout) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.FocusScan,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3
                            )
                        }
                    }
                    Button(
                        onClick = onStartScan,
                        shape = RoundedCornerShape(50),
                        colors = appPrimaryButtonColors(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(buttonTestTag)
                    ) {
                        Icon(
                            imageVector = AppIcons.Camera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.FocusScan,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Button(
                        onClick = onStartScan,
                        shape = RoundedCornerShape(50),
                        colors = appPrimaryButtonColors(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(buttonTestTag)
                    ) {
                        Icon(
                            imageVector = AppIcons.Camera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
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
fun DiseaseGuideCard(
    entry: DiseaseGuideEntry,
    language: AppLanguage,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    initialExpanded: Boolean = false,
    similarEntries: List<DiseaseGuideEntry> = emptyList(),
    onSelectSimilarEntry: ((DiseaseGuideEntry) -> Unit)? = null,
    onScanCrop: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BANGLA
    var showMoreDetails by remember(entry.id, initialExpanded) { mutableStateOf(initialExpanded) }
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

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("guide_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${strings.guideSymptomsLabel}: ${if (isBn) entry.symptomsBn else entry.symptomsEn}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.guideControlLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                actions.forEachIndexed { idx, step ->
                    Text(
                        text = "${localizeDigits((idx + 1).toString(), language)}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showMoreDetails = !showMoreDetails }
                            .testTag("guide_details_toggle_${entry.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasExtraDetails) {
                                strings.guideMoreDetailsLabel
                            } else {
                                strings.nearbyCardTitle
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showMoreDetails) AppIcons.ChevronUp else AppIcons.ChevronDown,
                            contentDescription = strings.guideMoreDetailsLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val reduceMotion = LocalReduceMotion.current
                    AnimatedVisibility(
                        visible = showMoreDetails,
                        enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                        exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guide_nearby_box_${entry.id}")
                        ) {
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

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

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
                }
            }

            if (similarEntries.isNotEmpty() && onSelectSimilarEntry != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.guideSimilarDiseasesTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        similarEntries.take(4).forEach { similar ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = standardTonalSurfaceColor(),
                                border = appCardBorder(),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSelectSimilarEntry(similar) }
                                    .testTag("guide_similar_chip_${similar.id}")
                            ) {
                                Text(
                                    text = if (isBn) similar.titleBn else similar.titleEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (onScanCrop != null) {
                FilledTonalButton(
                    onClick = onScanCrop,
                    shape = RoundedCornerShape(50),
                    colors = appTonalButtonColors(),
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
    val geoUri = NearbyLocatorService.buildMapsSearchUri(label, lat, lon)
    val webUri = if (lat != null && lon != null) {
        "https://www.google.com/maps/search/?api=1&query=$lat,$lon".toUri()
    } else {
        "https://www.google.com/maps/search/?api=1&query=${Uri.encode(label)}".toUri()
    }
    val primary = Intent(Intent.ACTION_VIEW, geoUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    NearbyLocatorService.launchMapsIntent(context, primary, geoUri, webUri)
}

internal fun openMapsCategorySearch(context: Context, query: String, lat: Double?, lon: Double?) {
    val (primary, webFallback) = NearbyLocatorService.buildMapsQueryIntent(query, lat, lon)
    NearbyLocatorService.launchMapsIntent(context, primary, webFallback, webFallback)
}

/**
 * Unified 2.8 pattern for empty and error states: icon + single clear sentence + optional 1 button.
 */
@Composable
fun AppEmptyOrErrorStateCard(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionTag: String = "state_action_button",
    isError: Boolean = false,
    onAction: (() -> Unit)? = null
) {
    val containerColor = standardTonalSurfaceColor()
    val iconContainer = MaterialTheme.colorScheme.secondaryContainer
    val iconTint = MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    colors = appTonalButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(actionTag)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun AppSkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (reduceMotion) {
        0.45f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton_pulse")
        val animated by transition.animateFloat(
            initialValue = 0.34f,
            targetValue = 0.68f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton_alpha"
        )
        animated
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
    )
}

@Composable
fun SkeletonScanList(
    count: Int = 3,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("skeleton_scan_list")
    ) {
        repeat(count) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppSkeletonBox(
                        modifier = Modifier.size(56.dp),
                        height = 56.dp,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppSkeletonBox(modifier = Modifier.fillMaxWidth(0.68f), height = 16.dp)
                        AppSkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 12.dp)
                    }
                    AppSkeletonBox(
                        modifier = Modifier.width(64.dp),
                        height = 24.dp,
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }
    }
}

@Stable
class TextToSpeechController(
    val isSpeaking: Boolean,
    val isPaused: Boolean,
    val speechRate: Float,
    val isLanguageAvailable: Boolean,
    val speak: (String) -> Unit,
    val pause: () -> Unit,
    val resume: () -> Unit,
    val setSpeechRate: (Float) -> Unit,
    val stop: () -> Unit,
    val openTtsSettings: () -> Unit
)

@Composable
fun rememberTextToSpeechController(language: AppLanguage): TextToSpeechController {
    val context = LocalContext.current
    var isSpeaking by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var speechRate by remember { mutableStateOf(1.0f) }
    var isLanguageAvailable by remember { mutableStateOf(true) }
    val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val queuedSentencesRef = remember { mutableStateOf<List<String>>(emptyList()) }
    val currentIndexRef = remember { mutableStateOf(0) }
    val locale = remember(language) {
        if (language == AppLanguage.BANGLA) Locale.forLanguageTag("bn-BD") else Locale.US
    }

    fun checkLocaleSupport(engine: TextToSpeech?, targetLocale: Locale): Boolean {
        if (engine == null) return true
        val res = runCatching { engine.isLanguageAvailable(targetLocale) }
            .getOrDefault(TextToSpeech.LANG_MISSING_DATA)
        return res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
    }

    fun speakNextFromQueue(engine: TextToSpeech?, startIndex: Int, rate: Float) {
        val items = queuedSentencesRef.value
        if (engine == null || startIndex >= items.size) {
            isSpeaking = false
            isPaused = false
            return
        }
        currentIndexRef.value = startIndex
        engine.language = locale
        engine.setSpeechRate(rate)
        isSpeaking = true
        isPaused = false
        for (idx in startIndex until items.size) {
            val mode = if (idx == startIndex) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(items[idx], mode, null, "tts_seg_$idx")
        }
    }

    DisposableEffect(context) {
        var initializedTts: TextToSpeech? = null
        runCatching {
            initializedTts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        initializedTts?.language = locale
                        isLanguageAvailable = checkLocaleSupport(initializedTts, locale)
                    }
                }
            }.apply {
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val idx = utteranceId?.removePrefix("tts_seg_")?.toIntOrNull()
                        if (idx != null) {
                            currentIndexRef.value = idx
                        }
                        isSpeaking = true
                        isPaused = false
                    }

                    override fun onDone(utteranceId: String?) {
                        val idx = utteranceId?.removePrefix("tts_seg_")?.toIntOrNull()
                        val lastIdx = queuedSentencesRef.value.lastIndex
                        if (idx == null || idx >= lastIdx) {
                            isSpeaking = false
                            isPaused = false
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (!isPaused) {
                            isSpeaking = false
                        }
                    }
                })
            }
            ttsRef.value = initializedTts
        }
        onDispose {
            isSpeaking = false
            isPaused = false
            runCatching {
                ttsRef.value?.stop()
                ttsRef.value?.shutdown()
            }
            ttsRef.value = null
        }
    }

    return remember(isSpeaking, isPaused, speechRate, isLanguageAvailable, locale) {
        TextToSpeechController(
            isSpeaking = isSpeaking,
            isPaused = isPaused,
            speechRate = speechRate,
            isLanguageAvailable = isLanguageAvailable,
            speak = { text ->
                val engine = ttsRef.value
                isLanguageAvailable = checkLocaleSupport(engine, locale)
                if (engine != null && text.isNotBlank()) {
                    val chunks = text.split(Regex("(?<=[।.!?\\n])\\s+"))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .ifEmpty { listOf(text.trim()) }
                    queuedSentencesRef.value = chunks
                    runCatching {
                        speakNextFromQueue(engine, 0, speechRate)
                    }.onFailure {
                        isSpeaking = false
                        isPaused = false
                    }
                }
            },
            pause = {
                if (isSpeaking && !isPaused) {
                    isPaused = true
                    isSpeaking = false
                    runCatching { ttsRef.value?.stop() }
                }
            },
            resume = {
                val engine = ttsRef.value
                if (isPaused && engine != null) {
                    runCatching {
                        speakNextFromQueue(engine, currentIndexRef.value, speechRate)
                    }.onFailure {
                        isSpeaking = false
                        isPaused = false
                    }
                }
            },
            setSpeechRate = { newRate ->
                val clamped = newRate.coerceIn(0.8f, 1.2f)
                speechRate = clamped
                val engine = ttsRef.value
                if (engine != null && isSpeaking) {
                    runCatching {
                        speakNextFromQueue(engine, currentIndexRef.value, clamped)
                    }
                }
            },
            stop = {
                isSpeaking = false
                isPaused = false
                currentIndexRef.value = 0
                queuedSentencesRef.value = emptyList()
                runCatching { ttsRef.value?.stop() }
            },
            openTtsSettings = {
                val settingsIntent = Intent("com.android.settings.TTS_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val launchedSettings = runCatching { context.startActivity(settingsIntent) }.isSuccess
                if (!launchedSettings) {
                    runCatching { context.startActivity(installIntent) }
                }
            }
        )
    }
}



