package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ReminderStatus
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.offline.ScanImageCodec
import com.example.data.repository.RemoteConfigRepository
import com.example.data.weather.MET_NORWAY_LICENSE_URL
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherRiskLevel
import java.util.Locale
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.AppEmptyOrErrorStateCard
import com.example.ui.components.HealthStatusBadge
import com.example.ui.components.HomeCareRemindersCard
import com.example.ui.components.ReminderBar
import com.example.ui.components.SkeletonScanList
import com.example.ui.components.cropIconFor
import com.example.ui.components.formatTimestamp
import com.example.ui.components.localizeDigits
import com.example.ui.theme.AppIcons
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appCardElevation
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.heroGradientColors
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import com.example.ui.viewmodel.UiState
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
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
    modifier: Modifier = Modifier,
    upcomingReminders: List<CareReminder> = emptyList(),
    activeRemindersByScanId: Map<String, CareReminder> = emptyMap(),
    canScheduleExactAlarms: Boolean = true,
    onMarkReminderDone: (String) -> Unit = {},
    onSnoozeReminder: (String) -> Unit = {},
    onDeleteReminder: (String) -> Unit = {},
    onOpenReminderScan: (String) -> Unit = {},
    onRequestExactAlarmPermission: () -> Unit = {},
    onAddReminderClick: () -> Unit = {},
    onOpenReminderHub: () -> Unit = {},
    onOpenFarms: () -> Unit = {},
    onRetry: () -> Unit = {},
    weatherAlertsEnabled: Boolean = RemoteConfigRepository.shared().snapshot.value.weatherAlertsEnabled,
    weatherReport: WeatherReport? = null,
    isWeatherLoading: Boolean = false,
    weatherError: String? = null,
    onRefreshWeather: () -> Unit = {},
    activePlans: List<TreatmentPlan> = emptyList(),
    onOpenPlanScan: (String) -> Unit = {},
    newUiEnabled: Boolean = RemoteConfigRepository.shared().snapshot.value.newUiEnabled
) {
    val farms = (farmsState as? UiState.Success)?.data.orEmpty()
    val scans = (scansState as? UiState.Success)?.data.orEmpty()
    val healthyCount = remember(scans) { scans.count { it.statusEnum() == HealthStatus.HEALTHY } }
    val attentionCount = remember(scans) { scans.count { it.statusEnum() != HealthStatus.HEALTHY } }
    val openPlans = remember(activePlans) {
        activePlans.filter { it.statusEnum() != TreatmentPlanStatus.COMPLETED }
    }
    val activeTreatmentsCount = remember(scans, openPlans) {
        maxOf(openPlans.size, scans.count { it.treatmentStartedAt != null })
    }

    val dueTodayCount = remember(upcomingReminders) {
        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        upcomingReminders.count {
            it.statusEnum() != ReminderStatus.DONE && it.triggerAtEpochMs <= endOfToday
        }
    }

    var showWeatherReadinessDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("home_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Greeting
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.homeGreeting,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: strings.homeFarmerFallback,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. "Today" Card (gated by Remote Config new_ui_enabled kill switch)
            if (newUiEnabled) {
                item {
                    HomeTodayCard(
                        dueTodayCount = dueTodayCount,
                        activeTreatmentsCount = activeTreatmentsCount,
                        openPlans = openPlans,
                        hasFarms = farms.isNotEmpty(),
                        hasScans = scans.isNotEmpty(),
                        weatherAlertsEnabled = weatherAlertsEnabled,
                        weatherReport = weatherReport,
                        isWeatherLoading = isWeatherLoading,
                        strings = strings,
                        language = language,
                        onReviewReminders = onOpenReminderHub,
                        onOpenPlanScan = onOpenPlanScan,
                        onAddFarm = onOpenFarms,
                        onStartScan = { onStartScan(CropType.AUTO) },
                        onWeatherRiskClick = {
                            showWeatherReadinessDialog = true
                            if (weatherAlertsEnabled && weatherReport == null && !isWeatherLoading && isOnline) {
                                onRefreshWeather()
                            }
                        }
                    )
                }
            }

            // 3. Large Scan Hero Card (Hero Surface — houses the single filled primary CTA on Home)
            item {
                HomeScanHeroCard(
                    strings = strings,
                    onStartScan = { onStartScan(CropType.AUTO) }
                )
            }

            // 4. Farm Health Strip / Loading Skeleton / Error Retry
            when {
                farmsState is UiState.Loading || scansState is UiState.Loading -> {
                    item {
                        SkeletonScanList(
                            count = 3,
                            modifier = Modifier.testTag("home_loading_skeleton")
                        )
                    }
                }
                farmsState is UiState.Error || scansState is UiState.Error -> {
                    val errorMsg = (scansState as? UiState.Error)?.message
                        ?: (farmsState as? UiState.Error)?.message
                        ?: strings.errorGeneric
                    item {
                        AppEmptyOrErrorStateCard(
                            icon = AppIcons.AlertTriangle,
                            message = errorMsg,
                            actionLabel = strings.retryButton,
                            actionTag = "home_retry_button",
                            isError = true,
                            onAction = onRetry,
                            modifier = Modifier.testTag("home_error_card")
                        )
                    }
                }
                else -> {
                    item {
                        if (farms.isNotEmpty()) {
                            HomeFarmHealthStrip(
                                farms = farms,
                                healthyCount = healthyCount,
                                attentionCount = attentionCount,
                                strings = strings,
                                language = language,
                                onOpenFarms = onOpenFarms
                            )
                        } else {
                            HomeAddFirstFarmCard(
                                strings = strings,
                                onOpenFarms = onOpenFarms
                            )
                        }
                    }

                    // 5. Recent Scans (max 5 + "See all", hidden when empty)
                    if (scans.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.homeRecentTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenHistory,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("home_see_all_button")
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

                        items(
                            items = scans.take(5),
                            key = { it.id.ifBlank { it.hashCode().toString() } }
                        ) { scan ->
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

            // 6. Quick Crop Chips (Action Outlined Chips)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                shape = RoundedCornerShape(50),
                                color = standardTonalSurfaceColor(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onStartScan(crop) }
                                    .testTag("quick_crop_${crop.wireName.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = cropIconFor(crop),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(17.dp)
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

            // 7. All Upcoming Reminders grouped Today / Tomorrow / Later in compact rows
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
                    onAddReminderClick = onAddReminderClick,
                    onOpenReminderHub = onOpenReminderHub
                )
            }
        }
    }

    if (showWeatherReadinessDialog) {
        HomeWeatherRiskDialog(
            weatherAlertsEnabled = weatherAlertsEnabled,
            weatherReport = weatherReport,
            isWeatherLoading = isWeatherLoading,
            weatherError = weatherError,
            isOnline = isOnline,
            strings = strings,
            language = language,
            onRefresh = onRefreshWeather,
            onDismiss = { showWeatherReadinessDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeWeatherRiskDialog(
    weatherAlertsEnabled: Boolean,
    weatherReport: WeatherReport?,
    isWeatherLoading: Boolean,
    weatherError: String?,
    isOnline: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("weather_risk_readiness_dialog"),
        icon = {
            Icon(
                imageVector = AppIcons.CloudQueue,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = strings.homeWeatherRiskCheckLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!weatherAlertsEnabled || weatherReport == null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (weatherAlertsEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_risk_status_pill")
                    ) {
                        Text(
                            text = if (weatherAlertsEnabled) {
                                strings.weatherRiskStatusOn
                            } else {
                                strings.weatherRiskStatusOff
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (weatherAlertsEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    if (weatherAlertsEnabled && isWeatherLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = strings.weatherLoadingLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (weatherAlertsEnabled && !weatherError.isNullOrBlank()) {
                        Text(
                            text = weatherError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = strings.weatherRiskDialogDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val riskWord = when (weatherReport.riskLevel) {
                        WeatherRiskLevel.LOW -> strings.weatherRiskLevelLow
                        WeatherRiskLevel.MODERATE -> strings.weatherRiskLevelModerate
                        WeatherRiskLevel.HIGH -> strings.weatherRiskLevelHigh
                    }
                    val riskColors = when (weatherReport.riskLevel) {
                        WeatherRiskLevel.LOW -> statusHealthyColors()
                        WeatherRiskLevel.MODERATE -> statusMildColors()
                        WeatherRiskLevel.HIGH -> statusSevereColors()
                    }
                    val adviceText = when (weatherReport.riskLevel) {
                        WeatherRiskLevel.LOW -> strings.weatherAdviceLowRisk
                        WeatherRiskLevel.MODERATE -> strings.weatherAdviceModerateRisk
                        WeatherRiskLevel.HIGH -> strings.weatherAdviceHighRisk
                    }
                    val sprayText = if (weatherReport.spraySuitable) {
                        strings.weatherSpraySuitableLabel
                    } else {
                        strings.weatherSprayAvoidLabel
                    }

                    if (isWeatherLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.MapPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = weatherReport.locationLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = localizeDigits(
                                    "${WeatherRepository.formatRoundedTemp(weatherReport.temperatureC)}°C",
                                    language
                                ),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = weatherIconFor(weatherReport.symbolCode),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = WeatherRepository.symbolCodeLabel(weatherReport.symbolCode, strings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeatherMetricBadge(
                            label = localizeDigits(
                                String.format(strings.weatherHumidityShortFmt, weatherReport.humidityPercent),
                                language
                            )
                        )
                        WeatherMetricBadge(
                            label = "${strings.weatherRainAmountLabel}: ${
                                localizeDigits(
                                    String.format(Locale.US, strings.weatherRainMmFmt, weatherReport.precipitationMm),
                                    language
                                )
                            }"
                        )
                        WeatherMetricBadge(
                            label = "${strings.weatherWindLabel}: ${
                                localizeDigits(
                                    String.format(Locale.US, strings.weatherWindMsFmt, weatherReport.windSpeedMs),
                                    language
                                )
                            }"
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = riskColors.container,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_risk_status_pill")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (weatherReport.riskLevel) {
                                        WeatherRiskLevel.LOW -> AppIcons.CheckCircle
                                        WeatherRiskLevel.MODERATE -> AppIcons.AlertTriangle
                                        WeatherRiskLevel.HIGH -> AppIcons.AlertCircle
                                    },
                                    contentDescription = null,
                                    tint = riskColors.content,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "$riskWord (${strings.weatherRiskEarlyEstimateLabel}) • $sprayText",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = riskColors.content
                                )
                            }
                            Text(
                                text = adviceText,
                                style = MaterialTheme.typography.bodySmall,
                                color = riskColors.content
                            )
                        }
                    }

                    if (weatherReport.dailyForecast.isNotEmpty()) {
                        Text(
                            text = strings.weatherForecast3DayTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            weatherReport.dailyForecast.take(3).forEachIndexed { index, day ->
                                val dayLabel = when (index) {
                                    0 -> strings.weatherTodayLabel
                                    1 -> strings.weatherTomorrowLabel
                                    else -> localizeDigits(day.dateIso.takeLast(5), language)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = dayLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = weatherIconFor(day.symbolCode),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = WeatherRepository.symbolCodeLabel(day.symbolCode, strings),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = localizeDigits(
                                                    "${WeatherRepository.formatRoundedTemp(day.tempMinC)}°–${WeatherRepository.formatRoundedTemp(day.tempMaxC)}°",
                                                    language
                                                ),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = localizeDigits(
                                                    String.format(Locale.US, strings.weatherRainMmFmt, day.precipitationMm),
                                                    language
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (weatherReport.fromCache || !isOnline) {
                        Text(
                            text = strings.weatherOfflineCacheHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MetNorwayAttributionRow(
                        strings = strings,
                        modifier = Modifier.testTag("weather_dialog_attribution")
                    )
                    if (!weatherError.isNullOrBlank()) {
                        Text(
                            text = weatherError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        dismissButton = if (weatherAlertsEnabled) {
            {
                TextButton(
                    onClick = onRefresh,
                    enabled = !isWeatherLoading,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("weather_risk_refresh_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.weatherRefreshBtn)
                }
            }
        } else {
            null
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("weather_risk_dialog_close_button")
            ) {
                Text(strings.close)
            }
        }
    )
}

@Composable
private fun WeatherMetricBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeTodayCard(
    dueTodayCount: Int,
    activeTreatmentsCount: Int,
    openPlans: List<TreatmentPlan>,
    hasFarms: Boolean,
    hasScans: Boolean,
    weatherAlertsEnabled: Boolean,
    weatherReport: WeatherReport?,
    isWeatherLoading: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onReviewReminders: () -> Unit,
    onOpenPlanScan: (String) -> Unit,
    onAddFarm: () -> Unit,
    onStartScan: () -> Unit,
    onWeatherRiskClick: () -> Unit = {}
) {
    val mildColors = statusMildColors()

    // Standard Elevated Tonal Surface — zero border
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Calendar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.homeTodayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Weather-risk chip backed by live MET Norway telemetry when enabled
                val chipRiskColors = when {
                    !weatherAlertsEnabled || weatherReport == null -> null
                    weatherReport.riskLevel == WeatherRiskLevel.LOW -> statusHealthyColors()
                    weatherReport.riskLevel == WeatherRiskLevel.MODERATE -> statusMildColors()
                    else -> statusSevereColors()
                }
                val weatherChipLabel = when {
                    !weatherAlertsEnabled ->
                        "${strings.homeWeatherRiskCheckLabel}: ${strings.homeWeatherRiskDisabledStatus}"
                    weatherReport != null -> {
                        val riskWord = when (weatherReport.riskLevel) {
                            WeatherRiskLevel.LOW -> strings.weatherRiskLevelLow
                            WeatherRiskLevel.MODERATE -> strings.weatherRiskLevelModerate
                            WeatherRiskLevel.HIGH -> strings.weatherRiskLevelHigh
                        }
                        val formattedBase = localizeDigits(
                            String.format(
                                strings.weatherChipLiveFmt,
                                WeatherRepository.formatRoundedTemp(weatherReport.temperatureC),
                                riskWord
                            ),
                            language
                        )
                        "$formattedBase (${strings.weatherRiskEarlyEstimateLabel})"
                    }
                    isWeatherLoading ->
                        "${strings.homeWeatherRiskCheckLabel}: ${strings.weatherLoadingLabel}"
                    else ->
                        "${strings.homeWeatherRiskCheckLabel}: ${strings.homeWeatherRiskTodoStatus}"
                }
                Surface(
                    onClick = onWeatherRiskClick,
                    shape = RoundedCornerShape(50),
                    color = chipRiskColors?.container ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_weather_risk_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                chipRiskColors != null && weatherReport?.riskLevel != WeatherRiskLevel.LOW ->
                                    AppIcons.AlertTriangle
                                chipRiskColors != null -> AppIcons.CloudCheck
                                else -> AppIcons.CloudQueue
                            },
                            contentDescription = strings.homeWeatherRiskCheckLabel,
                            tint = chipRiskColors?.content ?: MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = weatherChipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = chipRiskColors?.content ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (chipRiskColors != null) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (dueTodayCount > 0 || activeTreatmentsCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (dueTodayCount > 0) {
                        Surface(
                            color = mildColors.container,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("home_today_due_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Bell,
                                    contentDescription = null,
                                    tint = mildColors.content,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = localizeDigits(
                                        String.format(strings.homeTodayDueFmt, dueTodayCount),
                                        language
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = mildColors.content,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (activeTreatmentsCount > 0) {
                        val healthyColors = statusHealthyColors()
                        Surface(
                            color = healthyColors.container,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("home_today_treatments_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.MedicalBag,
                                    contentDescription = null,
                                    tint = healthyColors.content,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = localizeDigits(
                                        String.format(
                                            strings.homeTodayActiveTreatmentFmt,
                                            activeTreatmentsCount
                                        ),
                                        language
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = healthyColors.content,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = strings.homeTodayClearDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (openPlans.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    openPlans.take(2).forEach { plan ->
                        val nextStep = plan.parsedSteps().firstOrNull { !it.isDone }
                        Surface(
                            onClick = { onOpenPlanScan(plan.scanId) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_today_plan_${plan.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${plan.cropDisplayName} • ${plan.diseaseName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (nextStep != null) {
                                        Text(
                                            text = nextStep.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = AppIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (weatherAlertsEnabled && weatherReport != null) {
                MetNorwayAttributionRow(
                    strings = strings,
                    modifier = Modifier.testTag("home_weather_attribution")
                )
            }

            // Next best action = Secondary Tonal Button (NOT filled primary)
            val (nextLabel, nextIcon, nextClick) = when {
                dueTodayCount > 0 -> Triple(
                    strings.homeTodayReviewRemindersAction,
                    AppIcons.Bell,
                    onReviewReminders
                )
                !hasScans -> Triple(
                    strings.homeTodayFirstScanAction,
                    AppIcons.Camera,
                    onStartScan
                )
                !hasFarms -> Triple(
                    strings.homeTodayAddFarmAction,
                    AppIcons.Farms,
                    onAddFarm
                )
                else -> Triple(
                    strings.homeTodayFirstScanAction,
                    AppIcons.FocusScan,
                    onStartScan
                )
            }
            FilledTonalButton(
                onClick = nextClick,
                shape = RoundedCornerShape(14.dp),
                colors = appTonalButtonColors(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_today_next_action_button")
            ) {
                Icon(
                    imageVector = nextIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = nextLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeScanHeroCard(
    strings: UiStrings,
    onStartScan: () -> Unit
) {
    val heroColors = heroGradientColors(MaterialTheme.colorScheme.primary)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_scan_hero_card")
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
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = Color(0x2EFFFFFF),
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppIcons.Sprout,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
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
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        // Single Filled Primary Action on Home
                        Button(
                            onClick = onStartScan,
                            shape = RoundedCornerShape(16.dp),
                            colors = appPrimaryButtonColors(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeFarmHealthStrip(
    farms: List<FarmRecord>,
    healthyCount: Int,
    attentionCount: Int,
    strings: UiStrings,
    language: AppLanguage,
    onOpenFarms: () -> Unit
) {
    // Standard Tonal Surface — zero border
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_farm_health_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.homeFarmHealthTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpenFarms,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_manage_farms_button")
                ) {
                    Text(
                        text = strings.homeManageFarmsBtn,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = AppIcons.ArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Only show non-zero metrics (progressive disclosure)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Farms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = localizeDigits(
                                String.format(strings.homeFarmCountFmt, farms.size),
                                language
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (healthyCount > 0) {
                    val healthyColors = statusHealthyColors()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = healthyColors.container
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = null,
                                tint = healthyColors.content,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = localizeDigits(
                                    String.format(strings.homeHealthyCountFmt, healthyCount),
                                    language
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = healthyColors.content,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (attentionCount > 0) {
                    val mildColors = statusMildColors()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = mildColors.container
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.AlertTriangle,
                                contentDescription = null,
                                tint = mildColors.content,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = localizeDigits(
                                    String.format(strings.homeAttentionCountFmt, attentionCount),
                                    language
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = mildColors.content,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Compact farm overview row (up to 3 farms)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                farms.take(3).forEach { farm ->
                    val crop = CropType.fromWire(farm.primaryCrop)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = cropIconFor(crop),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${farm.name} • ${crop.label(strings)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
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

@Composable
private fun HomeAddFirstFarmCard(
    strings: UiStrings,
    onOpenFarms: () -> Unit
) {
    // Action Surface Level — outlined strictly because the whole card is tappable
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = actionCardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenFarms)
            .testTag("home_add_first_farm_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Farms,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = strings.homeAddFirstFarmTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.homeAddFirstFarmDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenFarms,
                shape = RoundedCornerShape(12.dp),
                colors = appOutlinedButtonColors(),
                border = actionCardBorder(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_add_first_farm_button")
            ) {
                Text(
                    text = strings.homeAddFirstFarmBtn,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
            }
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
    val thumbRaw = scan.effectiveThumbBase64()
    val thumbBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmap(thumbRaw),
        key1 = thumbRaw
    ) {
        if (value == null && !thumbRaw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(thumbRaw)
        }
    }
    // Action surface level (tappable scan card)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = actionCardBorder(),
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                HealthStatusBadge(status = scan.statusEnum(), strings = strings)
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
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.size(76.dp)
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
            if (showReminderBar && onReminderBarClick != null) {
                ReminderBar(
                    scanId = scan.id,
                    activeReminder = activeReminder,
                    strings = strings,
                    language = language,
                    onClick = onReminderBarClick
                )
            } else if (activeReminder != null) {
                val reminderColors = statusMildColors()
                val triggerLabel = remember(activeReminder.triggerAtEpochMs, language) {
                    formatTimestamp(Date(activeReminder.triggerAtEpochMs), language)
                }
                Surface(
                    color = reminderColors.container,
                    shape = RoundedCornerShape(50),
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
                            maxLines = 2,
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal fun weatherIconFor(symbolCode: String): androidx.compose.ui.graphics.vector.ImageVector {
    val base = WeatherRepository.baseSymbolCode(symbolCode)
    return when {
        base == "clearsky" || base == "fair" -> AppIcons.CloudCheck
        base.contains("thunder") -> AppIcons.AlertTriangle
        else -> AppIcons.CloudQueue
    }
}

@Composable
internal fun MetNorwayAttributionRow(
    strings: UiStrings,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = strings.aboutWeatherLicenseDesc
            ) {
                runCatching { uriHandler.openUri(MET_NORWAY_LICENSE_URL) }
            }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = strings.weatherAttributionText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = "• ${strings.aboutWeatherLicenseLink}",
            style = MaterialTheme.typography.labelSmall.copy(
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

