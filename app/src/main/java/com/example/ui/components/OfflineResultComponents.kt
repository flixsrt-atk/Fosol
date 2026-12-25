package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.AnalyticsEvents
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.CropType
import com.example.data.model.ImageIssue
import com.example.data.model.TrustLevel
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.OfflinePreliminaryReport
import com.example.data.offline.OfflineSymptomAnswers
import com.example.data.offline.SymptomAnswer
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflinePreliminaryCard(
    report: OfflinePreliminaryReport,
    cropType: CropType,
    farmName: String?,
    savedLocally: Boolean,
    strings: UiStrings,
    language: AppLanguage,
    onSelectSymptom: (VisualSymptomProfile) -> Unit,
    modifier: Modifier = Modifier,
    cachedNearbyAgro: NearbyAgroCacheEntity? = null,
    onAnswerQuestionnaire: (OfflineSymptomAnswers) -> Unit = {},
    onApplySuggestedCrop: (CropType) -> Unit = {},
    onSetCareReminder: (() -> Unit)? = null,
    onShareReportClick: ((String) -> Unit)? = null,
    onRetakePhotoClick: (() -> Unit)? = null,
    forceShowResult: Boolean = false
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BANGLA
    var showSignalsGrid by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_preliminary_card")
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

        if (report.requiresRetake && !forceShowResult) {
            val issue = report.qualityResult?.toPrimaryImageIssue()
                ?.takeIf { it != ImageIssue.NONE }
                ?: ImageIssue.TOO_BLURRY
            RetakePhotoCard(
                issue = issue,
                trustLevel = TrustLevel.RETAKE_REQUIRED,
                strings = strings,
                onRetakeClick = onRetakePhotoClick
            )
        }

        // Rough check header + Collapsible Color Signals Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = standardTonalSurfaceColor(),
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (report.usedMlClassifier) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("offline_ml_classifier_badge")
                                ) {
                                    Text(
                                        text = if (isBn) "অন-ডিভাইস এআই মডেল (LiteRT)" else "On-device AI (LiteRT)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("offline_rough_check_badge")
                                ) {
                                    Text(
                                        text = strings.offlineRoughCheckBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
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
                    if (!report.requiresRetake || forceShowResult) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("offline_confidence_pill")
                        ) {
                            Text(
                                text = String.format(strings.offlineConfidenceFmt, report.confidencePercent),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (!report.farmerNotes.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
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

                if (report.looksHealthy && (!report.requiresRetake || forceShowResult)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.offlineHealthyLikelyBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (report.lowLightWarning && !forceShowResult) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.offlineLowLightHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Collapsible 6-signal grid keeps metrics calm and scannable
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showSignalsGrid = !showSignalsGrid }
                            .padding(vertical = 4.dp)
                            .testTag("offline_metrics_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.offlineExpandSignalsLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = localizeDigits(
                                    "${strings.offlineMetricGreen} ${report.greenHealthyPct}% • " +
                                        "${strings.offlineMetricYellow} ${report.yellowChlorosisPct}% • " +
                                        "${strings.offlineMetricDark} ${report.darkLesionPct}%",
                                    language
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (showSignalsGrid) AppIcons.ChevronUp else AppIcons.ChevronDown,
                            contentDescription = strings.offlineExpandSignalsLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val reduceMotion = LocalReduceMotion.current
                    AnimatedVisibility(
                        visible = showSignalsGrid,
                        enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                        exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("offline_metrics_grid")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LeafMetricTile(
                                    label = strings.offlineMetricGreen,
                                    percent = report.greenHealthyPct,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                LeafMetricTile(
                                    label = strings.offlineMetricYellow,
                                    percent = report.yellowChlorosisPct,
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                LeafMetricTile(
                                    label = strings.offlineMetricDark,
                                    percent = report.darkLesionPct,
                                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!report.requiresRetake || forceShowResult) {
            if (cropType == CropType.AUTO && !forceShowResult) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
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
                                    text = "${String.format(strings.offlineAutoDetectedCropFmt, suggested.label(strings))} - ${strings.offlineDetectedCropApplyBtn}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            if (cropType != CropType.AUTO || forceShowResult) {
                if (report.isLowConfidence && !forceShowResult) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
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
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.offlineLowConfidenceBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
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

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = elevatedTonalSurfaceColor(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_primary_match_card")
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
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("offline_primary_confidence_badge")
                                ) {
                                    Text(
                                        text = "$confidencePct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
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

                        if (possibleCause.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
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
                                color = MaterialTheme.colorScheme.secondaryContainer,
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
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = standardTonalSurfaceColor(),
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
        }

        if ((!report.requiresRetake || forceShowResult) && onSetCareReminder != null) {
            FilledTonalButton(
                onClick = onSetCareReminder,
                colors = appTonalButtonColors(),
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

        OutlinedButton(
            onClick = {
                AnalyticsEvents.logShareClicked()
                val reportText = buildShareOfflineReportText(
                    report = report,
                    cropType = cropType,
                    farmName = farmName,
                    strings = strings,
                    language = language
                )
                if (onShareReportClick != null) {
                    onShareReportClick(reportText)
                } else {
                    launchShareDiagnosisIntent(
                        context = context,
                        text = reportText,
                        chooserTitle = strings.shareDiagnosisChooserTitle
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = appOutlinedButtonColors(),
            border = appOutlinedButtonBorder(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("offline_share_button")
        ) {
            Icon(
                imageVector = AppIcons.Share,
                contentDescription = strings.actionShareDiagnosis,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.actionShareDiagnosis,
                style = MaterialTheme.typography.labelLarge
            )
        }

        // Offline / Cached Nearby Agro Supply & DAE Agriculture Office Support
        val cachedLocation = cachedNearbyAgro?.locationLabel?.takeIf { it.isNotBlank() }
            ?: farmName?.takeIf { it.isNotBlank() }
            ?: strings.nearbyBangladeshAreaFallback
        val cachedPlaces = remember(cachedNearbyAgro) { cachedNearbyAgro?.placesList().orEmpty() }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = standardTonalSurfaceColor(),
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
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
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
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleMedium,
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
