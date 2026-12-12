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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.offlineBannerColors
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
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
        color = standardTonalSurfaceColor(),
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
fun DiseaseGuideCard(
    entry: DiseaseGuideEntry,
    language: AppLanguage,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onScanCrop: (() -> Unit)? = null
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

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("guide_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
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
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = PlusJakartaFontFamily),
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

                    AnimatedVisibility(visible = showMoreDetails) {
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

