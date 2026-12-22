package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.AnalyticsEvents
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CandidateDisease
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.FeedbackReason
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.NearbyPlace
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TrustLevel
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.offline.ScanImageCodec
import com.example.data.offline.TreatmentPlanGenerator
import com.example.data.units.LocalUnitSettings
import com.example.data.units.LocalUnitsConverter
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.actionCardBorder
import com.example.ui.theme.appAssistChipColors
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.heroGradientColors
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors
import com.example.ui.viewmodel.FollowUpUiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    onViewAllNearbyMapClick: (() -> Unit)? = null,
    onRetakePhotoClick: (() -> Unit)? = null,
    onReauthenticateClick: (() -> Unit)? = null,
    onShareReportClick: ((String) -> Unit)? = null,
    onSubmitFeedback: ((Boolean, FeedbackReason?) -> Unit)? = null,
    checkedActionSteps: Set<Int> = emptySet(),
    onToggleActionStepDone: ((Int) -> Unit)? = null,
    onLoadFullPhoto: (suspend (ScanRecord) -> Bitmap?)? = null,
    activePlan: TreatmentPlan? = null,
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    nearestOfficeWithPhone: NearbyPlace? = null,
    onStartTreatmentPlan: (() -> Unit)? = null,
    onTogglePlanStep: ((String) -> Unit)? = null,
    onUpdatePlanCheckpoints: ((List<Int>) -> Unit)? = null,
    onTakeFollowUpPhoto: (() -> Unit)? = null,
    onOpenInGuide: ((String) -> Unit)? = null,
    onSubmitStructuredFeedback: ((verdict: String, correctCropId: String?, correctDiseaseId: String?, photoConsent: Boolean, reason: FeedbackReason?) -> Unit)? = null,
    saveErrorMessage: String? = null,
    isRetryingSave: Boolean = false,
    onRetrySaveClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val ttsController = rememberTextToSpeechController(language)
    val status = scan.statusEnum()
    val issue = scan.imageIssueEnum()
    val trust = scan.trustLevelEnum()
    val isLowTrust = issue != ImageIssue.NONE ||
        trust == TrustLevel.RETAKE_REQUIRED ||
        trust == TrustLevel.LOW

    var questionInput by remember { mutableStateOf("") }
    var showMoreDetails by remember { mutableStateOf(false) }
    var showAgronomistSheet by remember(scan.id) { mutableStateOf(false) }
    var showMissingBanglaTtsDialog by remember { mutableStateOf(false) }
    var localCheckedSteps by remember(scan.id) { mutableStateOf(emptySet<Int>()) }
    val effectiveCheckedSteps = if (onToggleActionStepDone != null) checkedActionSteps else localCheckedSteps
    val toggleActionStep: (Int) -> Unit = { idx ->
        if (onToggleActionStepDone != null) {
            onToggleActionStepDone(idx)
        } else {
            localCheckedSteps = if (idx in localCheckedSteps) localCheckedSteps - idx else localCheckedSteps + idx
        }
    }

    val matchedGuideEntry = remember(scan.id, scan.diseaseName, scan.cropType, context) {
        TreatmentPlanGenerator.findMatchingGuideEntry(context, scan)
    }

    val spokenSummary = remember(scan, strings, status) {
        buildString {
            append(scan.cropDisplayName).append(". ")
            append(scan.diseaseName).append(". ")
            append(status.label(strings)).append(". ")
            if (scan.summary.isNotBlank()) append(scan.summary).append(" ")
            val steps = scan.immediateActions.take(3)
            if (steps.isNotEmpty()) {
                append(strings.resultWhatToDoNowTitle).append(": ")
                append(steps.joinToString(". ")).append(". ")
            }
            append(strings.resultSafetyLine)
        }
    }

    val derivedCause = remember(scan.diseaseName, scan.cropType, scan.summary, language) {
        val matched = AgronomyGuideCatalog.entries.firstOrNull { entry ->
            entry.cropType == scan.cropEnum() && (
                scan.diseaseName.contains(entry.titleEn, ignoreCase = true) ||
                    scan.diseaseName.contains(entry.titleBn, ignoreCase = true) ||
                    entry.keywords.any { scan.diseaseName.contains(it, ignoreCase = true) }
                )
        }
        matched?.resolvedPossibleCause(language)?.takeIf { it.isNotBlank() }
            ?: scan.summary.takeIf { it.isNotBlank() }
    }

    val thumbRaw = scan.effectiveThumbBase64()
    val savedPhotoBitmap by produceState(
        initialValue = ScanImageCodec.getCachedBitmapForScan(scan.id)
            ?: ScanImageCodec.getCachedBitmap(scan.imageBase64)
            ?: ScanImageCodec.getCachedBitmap(thumbRaw),
        key1 = scan.id,
        key2 = scan.imageBase64 ?: thumbRaw
    ) {
        val loadedFull = onLoadFullPhoto?.invoke(scan)
        if (loadedFull != null) {
            value = loadedFull
        } else if (value == null && !scan.imageBase64.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(scan.imageBase64)
        } else if (value == null && !thumbRaw.isNullOrBlank()) {
            value = ScanImageCodec.decodeFromBase64Async(thumbRaw)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnosis_detail_content")
    ) {
        AnimatedVisibility(
            visible = isTranslating,
            enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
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
        } else if (!saveErrorMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_save_error_banner")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AlertTriangle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.scanSaveFailedTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Text(
                        text = saveErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (onRetrySaveClick != null) {
                        Button(
                            onClick = onRetrySaveClick,
                            enabled = !isRetryingSave,
                            colors = appPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("diagnosis_retry_save_button")
                        ) {
                            if (isRetryingSave) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(strings.scanRetrySaveBtn)
                        }
                    }
                }
            }
        }

        val photo = savedPhotoBitmap
        if (photo != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = elevatedTonalSurfaceColor(),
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
                            .height(215.dp)
                    )
                    Surface(
                        color = Color(0xCC1E301B),
                        shape = RoundedCornerShape(50),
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
                                modifier = Modifier.size(15.dp)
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

        // 1. Hero / Verdict OR Low-Trust Retake Gate
        if (isLowTrust) {
            RetakePhotoCard(
                issue = issue,
                trustLevel = trust,
                strings = strings,
                onRetakeClick = onRetakePhotoClick
            )
            // Compact non-verdict context note (never styled as a confident diagnosis verdict)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_low_trust_summary_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrustLevelBadge(trustLevel = trust, strings = strings)
                        if (scan.confidencePercent > 0) {
                            Text(
                                text = "${strings.resultConfidence}: ${scan.confidencePercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = strings.resultLowTrustHeaderTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ScanCropMetaRow(scan = scan)
                    if (scan.summary.isNotBlank()) {
                        Text(
                            text = scan.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val heroColors = heroGradientColors(MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_verdict_hero_card")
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
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = scan.diseaseName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )

                                TrustLevelBadge(
                                    trustLevel = trust,
                                    strings = strings
                                )

                                if (scan.scientificName.isNotBlank()) {
                                    Text(
                                        text = scan.scientificName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                ScanCropMetaRow(scan = scan)

                                if (!scan.farmerNotes.isNullOrBlank()) {
                                    Surface(
                                        color = standardTonalSurfaceColor(),
                                        shape = RoundedCornerShape(12.dp),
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
        }

        // 2. Quick Care Actions (Reminder + Mark Treatment Started)
        if (onReminderBarClick != null || onSetReminderClick != null) {
            ReminderBar(
                scanId = scan.id,
                activeReminder = activeReminder,
                strings = strings,
                language = language,
                onClick = { (onReminderBarClick ?: onSetReminderClick)?.invoke() }
            )
        }

        val effectiveStartTreatment = if (!isLowTrust && activePlan == null) {
            onStartTreatmentPlan ?: onMarkTreatmentStarted
        } else {
            null
        }
        DiagnosisQuickActionsRow(
            scan = scan,
            strings = strings,
            language = language,
            onSetReminderClick = onSetReminderClick,
            onMarkTreatmentStarted = effectiveStartTreatment,
            onReadAloudClick = {
                if (ttsController.isSpeaking) {
                    ttsController.stop()
                } else if (ttsController.isPaused) {
                    ttsController.resume()
                } else {
                    if (language == AppLanguage.BANGLA && !ttsController.isLanguageAvailable) {
                        showMissingBanglaTtsDialog = true
                    } else {
                        ttsController.speak(spokenSummary)
                    }
                }
            },
            isReadingAloud = ttsController.isSpeaking,
            onShareClick = {
                AnalyticsEvents.logShareClicked()
                if (onShareReportClick != null) {
                    val reportText = buildShareDiagnosisText(
                        scan = scan,
                        strings = strings,
                        language = language
                    )
                    onShareReportClick(reportText)
                } else {
                    ShareReportBuilder.shareDiagnosisReportCard(
                        context = context,
                        scan = scan,
                        strings = strings,
                        language = language
                    )
                }
            }
        )

        if (ttsController.isSpeaking || ttsController.isPaused) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tts_playback_controls")
            ) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (ttsController.isPaused) ttsController.resume() else ttsController.pause()
                        },
                        colors = appTonalButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tts_pause_resume_btn")
                    ) {
                        Text(
                            text = if (ttsController.isPaused) strings.ttsResumeBtn else strings.ttsPauseBtn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = { ttsController.stop() },
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tts_stop_btn")
                    ) {
                        Text(strings.actionStopReading, style = MaterialTheme.typography.labelLarge)
                    }
                    listOf(0.8f, 1.0f, 1.2f).forEach { speed ->
                        val selected = kotlin.math.abs(ttsController.speechRate - speed) < 0.05f
                        val labelText = localizeDigits("${speed}x", language)
                        FilterChip(
                            selected = selected,
                            onClick = { ttsController.setSpeechRate(speed) },
                            colors = appFilterChipColors(),
                            border = appFilterChipBorder(selected),
                            label = { Text(labelText) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tts_speed_${speed}")
                        )
                    }
                }
            }
        }

        if (activePlan != null && onTogglePlanStep != null) {
            TreatmentPlanCard(
                plan = activePlan,
                strings = strings,
                language = language,
                onToggleStep = onTogglePlanStep,
                onUpdateFollowUpDays = { days -> onUpdatePlanCheckpoints?.invoke(days) },
                onTakeFollowUpPhoto = { (onTakeFollowUpPhoto ?: onRetakePhotoClick)?.invoke() }
            )
        }

        // 3. Action-First "What to do now" (max 3 checkable steps with icons)
        if (scan.immediateActions.isNotEmpty()) {
            WhatToDoNowCard(
                title = strings.resultWhatToDoNowTitle,
                steps = scan.immediateActions.take(3),
                checkedIndices = effectiveCheckedSteps,
                onToggleStep = toggleActionStep,
                modifier = Modifier.testTag("diagnosis_actions_card")
            )
        }

        // 4. Verified Allowlist Products + Safety Line (or Cultural/IPM + Krishi Officer 16123 Consultation Callout)
        val products = scan.parsedVerifiedRecommendedProducts()
        if (products.isNotEmpty()) {
            RecommendedProductsCard(
                products = products,
                strings = strings,
                localUnitSettings = localUnitSettings,
                language = language
            )
        } else if (status != HealthStatus.HEALTHY) {
            val isSevere = status == HealthStatus.SEVERE
            val severeColors = statusSevereColors()
            val cardColor = if (isSevere) severeColors.container else standardTonalSurfaceColor()
            val textColor = if (isSevere) severeColors.content else MaterialTheme.colorScheme.onSurface
            val iconColor = if (isSevere) severeColors.content else MaterialTheme.colorScheme.primary
            val calloutMessage = if (isSevere) {
                "${strings.resultSevereConsultOfficer} ${strings.resultAskOfficerProduct}"
            } else {
                strings.resultAskOfficerProduct
            }
            Surface(
                color = cardColor,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_consult_officer_callout")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AgroOffice,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = calloutMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:16123")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(dialIntent) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("result_call_krishi_16123_btn")
                    ) {
                        Icon(
                            imageVector = AppIcons.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.escalateCallKrishiCenterBtn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 5. Candidate Diseases (differential possibilities)
        val candidates = scan.parsedCandidateDiseases()
        if (candidates.isNotEmpty()) {
            CandidateDiseasesCard(
                candidates = candidates,
                isLowTrust = isLowTrust,
                strings = strings,
                language = language
            )
        }

        // 6. Collapsible Secondary Details (Plant Overview + Cause + Symptoms + Prevention Tips)
        val hasSecondaryDetails = !scan.plantOverview.isNullOrBlank() ||
            !derivedCause.isNullOrBlank() ||
            scan.symptoms.isNotEmpty() ||
            scan.preventionTips.isNotEmpty()
        if (hasSecondaryDetails) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = standardTonalSurfaceColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_more_details_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showMoreDetails = !showMoreDetails }
                            .padding(vertical = 6.dp)
                            .testTag("diagnosis_more_details_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.BookOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.resultMoreDetailsToggle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showMoreDetails) AppIcons.ChevronUp else AppIcons.ChevronDown,
                            contentDescription = strings.resultMoreDetailsToggle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = showMoreDetails,
                        enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                        exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            if (!scan.plantOverview.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = strings.resultPlantOverviewTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = scan.plantOverview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (!derivedCause.isNullOrBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("diagnosis_cause_section")
                                ) {
                                    Text(
                                        text = strings.resultCauseTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = derivedCause,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (scan.symptoms.isNotEmpty()) {
                                BulletGroupBlock(
                                    title = strings.resultSymptomsTitle,
                                    items = scan.symptoms
                                )
                            }
                            if (scan.preventionTips.isNotEmpty()) {
                                BulletGroupBlock(
                                    title = strings.resultPreventionTitle,
                                    items = scan.preventionTips
                                )
                            }
                        }
                    }
                }
            }
        }

        val shouldEscalateOfficer = status == HealthStatus.SEVERE ||
            trust == TrustLevel.LOW ||
            (activePlan?.consecutiveWorseCount ?: 0L) >= 2L
        if (shouldEscalateOfficer) {
            EscalateOfficerCard(
                strings = strings,
                nearestOfficeWithPhone = nearestOfficeWithPhone
            )
        }

        if (matchedGuideEntry != null && onOpenInGuide != null) {
            FilledTonalButton(
                onClick = { onOpenInGuide(matchedGuideEntry.id) },
                shape = RoundedCornerShape(16.dp),
                colors = appTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("result_read_more_guide_btn")
            ) {
                Icon(
                    imageVector = AppIcons.BookOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.resultReadMoreGuideBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 7. Nearby Agro Supply & DAE Support
        NearbySolutionsCard(
            scan = scan,
            strings = strings,
            cachedNearbyAgro = cachedNearbyAgro,
            onViewAllNearbyMapClick = onViewAllNearbyMapClick
        )

        // 8. Agronomist Referral & Safety Disclaimer (borderless tonal container)
        Surface(
            color = standardTonalSurfaceColor(),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diagnosis_agronomist_card")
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
                    text = strings.resultSafetyLine,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.resultDisclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 8.5. Quick Helpfulness & Structured Feedback (borderless tonal container)
        if (onSubmitFeedback != null || onSubmitStructuredFeedback != null || scan.feedbackHelpful != null) {
            DiagnosisFeedbackCard(
                scan = scan,
                strings = strings,
                language = language,
                onSubmitFeedback = onSubmitFeedback,
                onSubmitStructuredFeedback = onSubmitStructuredFeedback
            )
        }

        // 9. Follow-up Q&A inside a bottom sheet behind "Ask the agronomist"
        if (onAskFollowUp != null) {
            FilledTonalButton(
                onClick = { showAgronomistSheet = true },
                shape = RoundedCornerShape(16.dp),
                colors = appTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("diagnosis_ask_agronomist_button")
            ) {
                Icon(
                    imageVector = AppIcons.MessageCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.resultAskAgronomistBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showMissingBanglaTtsDialog) {
        AlertDialog(
            onDismissRequest = { showMissingBanglaTtsDialog = false },
            title = { Text(strings.ttsBanglaMissingTitle) },
            text = { Text(strings.ttsBanglaMissingBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMissingBanglaTtsDialog = false
                        ttsController.openTtsSettings()
                    },
                    modifier = Modifier.testTag("tts_open_settings_btn")
                ) {
                    Text(strings.ttsOpenSettingsBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMissingBanglaTtsDialog = false
                        ttsController.speak(spokenSummary)
                    }
                ) {
                    Text(strings.actionReadAloud)
                }
            }
        )
    }

    if (showAgronomistSheet && onAskFollowUp != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAgronomistSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("diagnosis_followup_card"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = AppIcons.AgroOffice,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.resultAskFollowUpTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showAgronomistSheet = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = strings.close,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            .size(50.dp)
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

                AnimatedVisibility(
                    visible = followUpState !is FollowUpUiState.Idle,
                    enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                    exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
                ) {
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
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (followUpState.requiresReauth) {
                                        strings.authSessionExpiredDesc
                                    } else {
                                        followUpState.message
                                    },
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (followUpState.requiresReauth && onReauthenticateClick != null) {
                                    Button(
                                        onClick = onReauthenticateClick,
                                        colors = appPrimaryButtonColors(),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("followup_reauth_button")
                                    ) {
                                        Text(strings.authReauthenticateBtn)
                                    }
                                }
                            }
                        }
                        FollowUpUiState.Idle -> Unit
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun WhatToDoNowCard(
    title: String,
    steps: List<String>,
    checkedIndices: Set<Int>,
    onToggleStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val stepIcons = listOf(AppIcons.Leaf, AppIcons.ShieldCheck, AppIcons.Clock)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = modifier.fillMaxWidth()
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
                    imageVector = AppIcons.MedicalBag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            steps.forEachIndexed { index, item ->
                val isChecked = index in checkedIndices
                val stepIcon = stepIcons.getOrElse(index) { AppIcons.CheckCircle }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isChecked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = if (isChecked) appCardBorder(accent = true) else actionCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .toggleable(
                            value = isChecked,
                            role = Role.Checkbox,
                            onValueChange = { onToggleStep(index) }
                        )
                        .testTag("diagnosis_action_step_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = stepIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanCropMetaRow(scan: ScanRecord) {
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
}

@Composable
private fun BulletGroupBlock(
    title: String,
    items: List<String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FollowUpAnswerBubble(question: String, answer: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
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
    modifier: Modifier = Modifier,
    numbered: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth()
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
                    fontWeight = FontWeight.Bold,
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

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnosis_nearby_card")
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

            Text(
                text = resolvedAdvisory,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                            .heightIn(min = 48.dp)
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
                            .heightIn(min = 48.dp)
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
                    FilledTonalButton(
                        onClick = onViewAllNearbyMapClick,
                        shape = RoundedCornerShape(16.dp),
                        colors = appTonalButtonColors(),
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
fun TrustLevelBadge(
    trustLevel: TrustLevel,
    strings: UiStrings,
    modifier: Modifier = Modifier
) {
    val healthyColors = statusHealthyColors()
    val mildColors = statusMildColors()
    val severeColors = statusSevereColors()
    val (bg, fg, icon, label) = when (trustLevel) {
        TrustLevel.HIGH -> Quadruple(
            healthyColors.container,
            healthyColors.content,
            AppIcons.ShieldCheck,
            strings.trustLevelHighLabel
        )
        TrustLevel.MEDIUM -> Quadruple(
            mildColors.container,
            mildColors.content,
            AppIcons.Info,
            strings.trustLevelMediumLabel
        )
        TrustLevel.LOW -> Quadruple(
            severeColors.container,
            severeColors.content,
            AppIcons.AlertTriangle,
            strings.trustLevelLowLabel
        )
        TrustLevel.RETAKE_REQUIRED -> Quadruple(
            severeColors.container,
            severeColors.content,
            AppIcons.Camera,
            strings.trustLevelRetakeLabel
        )
        TrustLevel.PRELIMINARY -> Quadruple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            AppIcons.Flask,
            strings.trustLevelPreliminaryLabel
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier.testTag("diagnosis_trust_level_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun RetakePhotoCard(
    issue: ImageIssue,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    trustLevel: TrustLevel = TrustLevel.RETAKE_REQUIRED,
    onRetakeClick: (() -> Unit)? = null
) {
    val severeColors = statusSevereColors()
    val tipText = when (issue) {
        ImageIssue.TOO_BLURRY -> strings.imageIssueBlurryTip
        ImageIssue.TOO_DARK -> strings.imageIssueTooDarkTip
        ImageIssue.TOO_FAR -> strings.imageIssueTooFarTip
        ImageIssue.NOT_A_PLANT -> strings.imageIssueNotPlantTip
        ImageIssue.GLARE -> strings.imageIssueGlareTip
        ImageIssue.NONE -> if (trustLevel == TrustLevel.LOW) {
            strings.imageIssueTooFarTip
        } else {
            strings.imageIssueBlurryTip
        }
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = severeColors.container,
        modifier = modifier
            .fillMaxWidth()
            .testTag("retake_photo_card")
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
                    imageVector = AppIcons.Camera,
                    contentDescription = strings.retakeCardTitle,
                    tint = severeColors.content,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = strings.retakeCardTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = severeColors.content
                )
            }
            Text(
                text = tipText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (onRetakeClick != null) {
                Button(
                    onClick = onRetakeClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = severeColors.content,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("retake_photo_action_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Camera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.retakeCardActionBtn,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CandidateDiseasesCard(
    candidates: List<CandidateDisease>,
    strings: UiStrings,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    isLowTrust: Boolean = false
) {
    val mildColors = statusMildColors()
    var expanded by remember(isLowTrust) { mutableStateOf(!isLowTrust) }
    val cardTitle = if (isLowTrust) {
        strings.candidateDiseasesLowTrustTitle
    } else {
        strings.candidateDiseasesTitle
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("candidate_diseases_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("candidate_diseases_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.AlertCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isLowTrust) {
                        Text(
                            text = strings.trustLevelLowLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = mildColors.content
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
                    contentDescription = cardTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            val reduceMotion = LocalReduceMotion.current
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.candidateDiseasesSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    candidates.forEach { candidate ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = candidate.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (candidate.confidencePercent > 0) {
                                        Surface(
                                            color = mildColors.container,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = localizeDigits("${candidate.confidencePercent}%", language),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = mildColors.content,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (candidate.scientificName.isNotBlank()) {
                                    Text(
                                        text = candidate.scientificName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (candidate.distinguishingHint.isNotBlank()) {
                                    Text(
                                        text = candidate.distinguishingHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecommendedProductsCard(
    products: List<RecommendedProduct>,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    localUnitSettings: LocalUnitSettings = LocalUnitSettings(),
    language: AppLanguage = AppLanguage.ENGLISH
) {
    val safeProducts = remember(products) { products.filter { it.isVerifiedDisplaySafe() } }
    if (safeProducts.isEmpty()) return
    val mildColors = statusMildColors()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recommended_products_card")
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
                    imageVector = AppIcons.Flask,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.recommendedProductsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            safeProducts.forEach { product ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = product.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (product.verificationRequired) {
                                Surface(
                                    color = mildColors.container,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = strings.recommendedProductsVerifyBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = mildColors.content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        if (product.activeIngredient.isNotBlank()) {
                            Text(
                                text = "${strings.recommendedProductsActiveIngredientLabel} ${product.activeIngredient}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val formattedDose = LocalUnitsConverter.formatVerifiedProductDose(
                            product = product,
                            settings = localUnitSettings,
                            language = language
                        )
                        if (formattedDose.isNotBlank()) {
                            Text(
                                text = "${strings.recommendedProductsDoseLabel} $formattedDose",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.waitingPeriod.isNotBlank()) {
                            Text(
                                text = "${strings.recommendedProductsWaitingPeriodLabel} ${product.waitingPeriod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.protectiveGear.isNotBlank()) {
                            Text(
                                text = "${strings.recommendedProductsGearLabel} ${product.protectiveGear}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.maxApplications != null) {
                            Text(
                                text = String.format(strings.recommendedProductsMaxAppsFmt, product.maxApplications),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.reapplyIntervalDays != null) {
                            Text(
                                text = String.format(strings.recommendedProductsReapplyFmt, product.reapplyIntervalDays),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.source.isNotBlank()) {
                            Text(
                                text = "${strings.recommendedProductsSourceLabel} ${product.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = mildColors.container,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnosis_safety_line")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.ShieldCheck,
                        contentDescription = null,
                        tint = mildColors.content,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.resultSafetyLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = mildColors.content,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Text(
                text = strings.recommendedProductsDisclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosisFeedbackCard(
    scan: ScanRecord,
    strings: UiStrings,
    onSubmitFeedback: ((Boolean, FeedbackReason?) -> Unit)?,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.ENGLISH,
    onSubmitStructuredFeedback: ((verdict: String, correctCropId: String?, correctDiseaseId: String?, photoConsent: Boolean, reason: FeedbackReason?) -> Unit)? = null
) {
    val context = LocalContext.current
    var localHelpful by remember(scan.id, scan.feedbackHelpful) {
        mutableStateOf(scan.feedbackHelpful)
    }
    var localReason by remember(scan.id, scan.feedbackReason) {
        mutableStateOf(scan.feedbackReasonEnum())
    }
    var selectedCropId by remember(scan.id) { mutableStateOf<String?>(scan.cropType) }
    var selectedDiseaseId by remember(scan.id) { mutableStateOf<String?>(null) }
    var photoConsent by remember(scan.id) { mutableStateOf(false) }
    var structuredSubmitted by remember(scan.id) { mutableStateOf(false) }
    val catalogEntries = remember(context) { DiseaseKnowledgeCatalog.loadEntries(context) }
    val filteredDiseases = remember(catalogEntries, selectedCropId) {
        val cropEnum = selectedCropId?.let { CropType.fromWire(it) }
        if (cropEnum == null || cropEnum == CropType.AUTO) {
            catalogEntries.take(8)
        } else {
            catalogEntries.filter { it.cropType == cropEnum }
        }
    }

    val healthyColors = statusHealthyColors()
    val mildColors = statusMildColors()
    val isEnabled = onSubmitFeedback != null || onSubmitStructuredFeedback != null

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("diagnosis_feedback_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (localHelpful == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.ThumbUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.feedbackCardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            localHelpful = true
                            localReason = null
                            onSubmitFeedback?.invoke(true, null)
                            onSubmitStructuredFeedback?.invoke("YES", null, null, photoConsent, null)
                        },
                        enabled = isEnabled,
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("feedback_yes_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.ThumbUp,
                            contentDescription = strings.feedbackYesBtn,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.feedbackYesBtn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            localHelpful = false
                            localReason = null
                            onSubmitFeedback?.invoke(false, null)
                        },
                        enabled = isEnabled,
                        shape = RoundedCornerShape(14.dp),
                        colors = appOutlinedButtonColors(),
                        border = appOutlinedButtonBorder(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("feedback_no_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.ThumbDown,
                            contentDescription = strings.feedbackNoBtn,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.feedbackNoBtn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                val isPositive = localHelpful == true
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_thanks_state")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isPositive) AppIcons.CheckCircle else AppIcons.Info,
                            contentDescription = null,
                            tint = if (isPositive) healthyColors.content else mildColors.content,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.feedbackThanksTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (isPositive) {
                            strings.feedbackThanksPositiveDesc
                        } else {
                            strings.feedbackThanksNegativeDesc
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isPositive && isEnabled) {
                        Text(
                            text = strings.feedbackReasonPrompt,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FeedbackReason.entries.forEach { reason ->
                                val selected = localReason == reason
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val nextReason = if (selected) null else reason
                                        localReason = nextReason
                                        onSubmitFeedback?.invoke(false, nextReason)
                                    },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(selected),
                                    label = { Text(reason.label(strings)) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("feedback_reason_${reason.wireName.lowercase()}")
                                )
                            }
                        }

                        if (onSubmitStructuredFeedback != null && !structuredSubmitted) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Text(
                                text = strings.feedbackSelectCropLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedCropId == null,
                                    onClick = {
                                        selectedCropId = null
                                        selectedDiseaseId = null
                                    },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(selectedCropId == null),
                                    label = { Text(strings.feedbackNotSureOption) },
                                    modifier = Modifier.testTag("feedback_crop_not_sure")
                                )
                                CropType.entries.filter { it != CropType.AUTO }.forEach { crop ->
                                    val chosen = selectedCropId == crop.wireName
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            selectedCropId = crop.wireName
                                            selectedDiseaseId = null
                                        },
                                        colors = appFilterChipColors(),
                                        border = appFilterChipBorder(chosen),
                                        label = { Text(crop.label(strings)) },
                                        modifier = Modifier.testTag("feedback_crop_${crop.wireName.lowercase()}")
                                    )
                                }
                            }

                            Text(
                                text = strings.feedbackSelectDiseaseLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedDiseaseId == null,
                                    onClick = { selectedDiseaseId = null },
                                    colors = appFilterChipColors(),
                                    border = appFilterChipBorder(selectedDiseaseId == null),
                                    label = { Text(strings.feedbackNotSureOption) },
                                    modifier = Modifier.testTag("feedback_disease_not_sure")
                                )
                                filteredDiseases.forEach { entry ->
                                    val chosen = selectedDiseaseId == entry.id
                                    val title = if (language == AppLanguage.BANGLA) entry.titleBn else entry.titleEn
                                    FilterChip(
                                        selected = chosen,
                                        onClick = { selectedDiseaseId = entry.id },
                                        colors = appFilterChipColors(),
                                        border = appFilterChipBorder(chosen),
                                        label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag("feedback_disease_${entry.id}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .toggleable(
                                        value = photoConsent,
                                        role = Role.Checkbox,
                                        onValueChange = { photoConsent = it }
                                    )
                                    .padding(vertical = 4.dp)
                                    .testTag("feedback_photo_consent_checkbox"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = photoConsent,
                                    onCheckedChange = null
                                )
                                Text(
                                    text = strings.feedbackPhotoConsentCheckbox,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    structuredSubmitted = true
                                    onSubmitStructuredFeedback(
                                        "NO",
                                        selectedCropId,
                                        selectedDiseaseId,
                                        photoConsent,
                                        localReason
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = appTonalButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("feedback_structured_submit_btn")
                            ) {
                                Text(strings.feedbackSubmitBtn, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
