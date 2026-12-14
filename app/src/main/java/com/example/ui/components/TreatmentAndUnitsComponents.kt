package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.NearbyPlace
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.units.AreaUnit
import com.example.data.units.DoseDisplayMode
import com.example.data.units.LocalUnitSettings
import com.example.data.units.LocalUnitsConverter
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.appOutlinedButtonBorder
import com.example.ui.theme.appOutlinedButtonColors
import com.example.ui.theme.appTonalButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.standardTonalSurfaceColor
import com.example.ui.theme.statusHealthyColors
import com.example.ui.theme.statusMildColors
import com.example.ui.theme.statusSevereColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TreatmentPlanCard(
    plan: TreatmentPlan,
    strings: UiStrings,
    language: AppLanguage,
    onToggleStep: (stepId: String) -> Unit,
    onUpdateFollowUpDays: (List<Int>) -> Unit,
    onTakeFollowUpPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = remember(plan.steps) { plan.parsedSteps() }
    val statusEnum = plan.statusEnum()
    var showEditDaysDialog by remember { mutableStateOf(false) }

    val statusColor = when (statusEnum) {
        TreatmentPlanStatus.IMPROVING, TreatmentPlanStatus.COMPLETED -> statusHealthyColors()
        TreatmentPlanStatus.WORSE -> statusSevereColors()
        TreatmentPlanStatus.ACTIVE, TreatmentPlanStatus.SAME -> statusMildColors()
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = elevatedTonalSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("treatment_plan_card")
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
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.treatmentPlanCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.container
                ) {
                    Text(
                        text = statusEnum.label(strings),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor.content,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (plan.consecutiveWorseCount >= 2L) {
                val severe = statusSevereColors()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = severe.container,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_worse_twice_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.AlertTriangle,
                            contentDescription = null,
                            tint = severe.content,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.treatmentPlanWorseEscalateNotice,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = severe.content
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { step ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (step.isDone) {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        } else {
                            standardTonalSurfaceColor()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleStep(step.stepId) }
                            .testTag("plan_step_${step.stepId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = step.isDone,
                                onCheckedChange = { onToggleStep(step.stepId) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (step.isDone) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    textDecoration = if (step.isDone) TextDecoration.LineThrough else null
                                )
                                Text(
                                    text = localizeDigits(
                                        String.format(strings.treatmentPlanDayOffsetFmt, step.dayOffset),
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.treatmentPlanFollowUpDaysLabel} ${
                        plan.followUpDays.joinToString(", ") {
                            localizeDigits(String.format(strings.treatmentPlanDayFmt, it.toInt()), language)
                        }
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { showEditDaysDialog = true },
                    modifier = Modifier.testTag("plan_edit_checkpoints_btn")
                ) {
                    Text(strings.treatmentPlanEditDaysBtn)
                }
            }

            Button(
                onClick = onTakeFollowUpPhoto,
                shape = RoundedCornerShape(14.dp),
                colors = appTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("plan_take_followup_btn")
            ) {
                Icon(
                    imageVector = AppIcons.Camera,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.treatmentPlanTakeFollowUpBtn, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showEditDaysDialog) {
        val currentDays = plan.followUpDays.map { it.toInt() }
        var day1 by remember { mutableStateOf(currentDays.getOrNull(0)?.toString() ?: "3") }
        var day2 by remember { mutableStateOf(currentDays.getOrNull(1)?.toString() ?: "7") }
        AlertDialog(
            onDismissRequest = { showEditDaysDialog = false },
            title = { Text(strings.treatmentPlanFollowUpDaysLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = day1,
                        onValueChange = { day1 = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text(strings.reminderDateLabel + " 1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = day2,
                        onValueChange = { day2 = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text(strings.reminderDateLabel + " 2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = listOfNotNull(
                            day1.toIntOrNull()?.coerceIn(1, 30),
                            day2.toIntOrNull()?.coerceIn(1, 30)
                        ).distinct().sorted().ifEmpty { listOf(3, 7) }
                        onUpdateFollowUpDays(parsed)
                        showEditDaysDialog = false
                    }
                ) {
                    Text(strings.reminderSaveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDaysDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun EscalateOfficerCard(
    strings: UiStrings,
    nearestOfficeWithPhone: NearbyPlace? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val severe = statusSevereColors()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = severe.container.copy(alpha = 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("escalate_officer_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Phone,
                    contentDescription = null,
                    tint = severe.content,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.escalateSectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = severe.content
                )
            }

            Button(
                onClick = { dialNumber(context, "16123") },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = severe.content,
                    contentColor = severe.container
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("call_krishi_16123_btn")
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

            val officePhone = nearestOfficeWithPhone?.phone?.trim()?.takeIf { it.isNotBlank() }
            if (officePhone != null) {
                OutlinedButton(
                    onClick = { dialNumber(context, officePhone) },
                    shape = RoundedCornerShape(14.dp),
                    colors = appOutlinedButtonColors(),
                    border = appOutlinedButtonBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("call_upazila_office_btn")
                ) {
                    Icon(
                        imageVector = AppIcons.AgroOffice,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(
                            strings.escalateCallUpazilaOfficeFmt,
                            "${nearestOfficeWithPhone.name} ($officePhone)"
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Text(
                text = strings.escalateServiceHoursNote,
                style = MaterialTheme.typography.bodySmall,
                color = severe.content.copy(alpha = 0.9f)
            )
        }
    }
}

private fun dialNumber(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalUnitsSettingsDialog(
    currentSettings: LocalUnitSettings,
    strings: UiStrings,
    language: AppLanguage,
    onSave: (LocalUnitSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var areaUnit by remember(currentSettings) { mutableStateOf(currentSettings.areaUnit) }
    var bighaSqMetersText by remember(currentSettings) {
        mutableStateOf(LocalUnitsConverter.formatCompactDecimal(currentSettings.sqMetersPerBigha))
    }
    var doseMode by remember(currentSettings) { mutableStateOf(currentSettings.doseDisplayMode) }
    var tankLitersText by remember(currentSettings) {
        mutableStateOf(LocalUnitsConverter.formatCompactDecimal(currentSettings.sprayerTankLiters))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.localUnitsDialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.localUnitsAreaUnitLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AreaUnit.entries.forEach { unit ->
                        val selected = areaUnit == unit
                        FilterChip(
                            selected = selected,
                            onClick = { areaUnit = unit },
                            label = { Text(unit.label(language)) },
                            colors = appFilterChipColors(),
                            border = appFilterChipBorder(selected),
                            modifier = Modifier.testTag("unit_chip_${unit.wireName}")
                        )
                    }
                }

                if (areaUnit == AreaUnit.BIGHA) {
                    OutlinedTextField(
                        value = bighaSqMetersText,
                        onValueChange = { bighaSqMetersText = it },
                        label = { Text(strings.localUnitsBighaSizeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Text(
                    text = strings.localUnitsDoseModeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val perLiterSelected = doseMode == DoseDisplayMode.PER_LITER
                    FilterChip(
                        selected = perLiterSelected,
                        onClick = { doseMode = DoseDisplayMode.PER_LITER },
                        label = { Text(strings.localUnitsDosePerLiter) },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(perLiterSelected),
                        modifier = Modifier.testTag("dose_mode_per_liter")
                    )
                    val perTankSelected = doseMode == DoseDisplayMode.PER_TANK
                    FilterChip(
                        selected = perTankSelected,
                        onClick = { doseMode = DoseDisplayMode.PER_TANK },
                        label = { Text(strings.localUnitsDosePerTank) },
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(perTankSelected),
                        modifier = Modifier.testTag("dose_mode_per_tank")
                    )
                }

                if (doseMode == DoseDisplayMode.PER_TANK) {
                    OutlinedTextField(
                        value = tankLitersText,
                        onValueChange = { tankLitersText = it },
                        label = { Text(strings.localUnitsTankSizeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = strings.localUnitsVerifiedOnlyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val bighaSqM = bighaSqMetersText.toDoubleOrNull()
                        ?: AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA
                    val tankLiters = tankLitersText.toDoubleOrNull() ?: 16.0
                    onSave(
                        LocalUnitSettings(
                            areaUnit = areaUnit,
                            sqMetersPerBigha = bighaSqM,
                            doseDisplayMode = doseMode,
                            sprayerTankLiters = tankLiters
                        ).sanitized()
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_local_units_btn")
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
