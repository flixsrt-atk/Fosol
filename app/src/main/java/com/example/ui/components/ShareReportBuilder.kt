package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.example.data.model.CropType
import com.example.data.model.ScanRecord
import com.example.data.offline.OfflinePreliminaryReport
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings

/**
 * Builds a privacy-safe plain-text diagnosis report suitable for Android's Share Sheet.
 *
 * Strictly omits exact GPS coordinates (latitude/longitude), user IDs, and raw image data.
 */
fun buildShareDiagnosisText(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage
): String {
    val isBn = language == AppLanguage.BANGLA
    val cropName = scan.cropDisplayName.trim().ifBlank { scan.cropEnum().label(strings) }
    val cropDetails = buildList {
        add(cropName)
        scan.cropVariety?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
        scan.farmName?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" • ")

    val diseaseTitle = buildString {
        append(scan.diseaseName.trim().ifBlank { "-" })
        if (scan.scientificName.isNotBlank()) {
            append(" (")
            append(scan.scientificName.trim())
            append(")")
        }
    }

    val lines = mutableListOf<String>()
    lines += strings.shareReportHeader
    lines += ""
    lines += "${strings.shareReportCropLabel}: $cropDetails"
    lines += "${strings.shareReportDiseaseLabel}: $diseaseTitle"
    lines += "${strings.shareReportStatusLabel}: ${scan.statusEnum().label(strings)}"
    if (scan.confidencePercent > 0L) {
        val confText = localizeDigits("${scan.confidencePercent}%", language)
        lines += "${strings.shareReportConfidenceLabel}: $confText"
    }

    val cleanSummary = scan.summary.trim()
    if (cleanSummary.isNotBlank() && cleanSummary != "-") {
        lines += ""
        lines += "${strings.shareReportSummaryLabel}: $cleanSummary"
    }

    val actions = scan.immediateActions.map { it.trim() }.filter { it.isNotEmpty() }
    if (actions.isNotEmpty()) {
        lines += ""
        lines += "${strings.shareReportActionsLabel}:"
        actions.forEachIndexed { index, step ->
            val bullet = localizeDigits("${index + 1}. $step", language)
            lines += bullet
        }
    }

    val products = scan.parsedRecommendedProducts()
    if (products.isNotEmpty()) {
        lines += ""
        lines += "${strings.shareReportProductsLabel}:"
        products.forEach { product ->
            val ingredientNote = product.activeIngredient.trim()
                .takeIf { it.isNotBlank() }
                ?.let { " ($it)" }
                .orEmpty()
            lines += if (isBn) {
                "• ${product.title.trim()}$ingredientNote"
            } else {
                "- ${product.title.trim()}$ingredientNote"
            }
        }
    }

    lines += ""
    lines += strings.shareReportSafetyFooter
    lines += strings.resultSafetyLine
    return lines.joinToString("\n")
}

/**
 * Builds a privacy-safe plain-text preliminary offline check report for sharing.
 */
fun buildShareOfflineReportText(
    report: OfflinePreliminaryReport,
    cropType: CropType,
    farmName: String?,
    strings: UiStrings,
    language: AppLanguage
): String {
    val isBn = language == AppLanguage.BANGLA
    val cropDetails = buildList {
        add(cropType.label(strings))
        report.cropVariety?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
        farmName?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" • ")

    val diagnosis = report.primaryDiagnosis
    val primaryGuide = report.primaryMatch

    val lines = mutableListOf<String>()
    lines += strings.shareReportHeader
    lines += strings.shareOfflinePreliminaryNote
    lines += ""
    lines += "${strings.shareReportCropLabel}: $cropDetails"

    if (diagnosis != null || primaryGuide != null) {
        val diseaseTitle = diagnosis?.let { if (isBn) it.diseaseNameBn else it.diseaseNameEn }
            ?: primaryGuide!!.let { if (isBn) it.titleBn else it.titleEn }
        val sciName = (diagnosis?.scientificName ?: primaryGuide?.scientificName.orEmpty()).trim()
        val status = diagnosis?.healthStatus ?: primaryGuide!!.severity
        val confidencePct = (diagnosis?.confidencePercent ?: report.confidencePercent).coerceIn(0, 100)
        val actions = (diagnosis?.let { if (isBn) it.immediateActionsBn else it.immediateActionsEn }
            ?: primaryGuide!!.let { if (isBn) it.immediateActionsBn else it.immediateActionsEn })
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val formattedTitle = if (sciName.isNotBlank()) "$diseaseTitle ($sciName)" else diseaseTitle
        lines += "${strings.shareReportDiseaseLabel}: $formattedTitle"
        lines += "${strings.shareReportStatusLabel}: ${status.label(strings)}"
        lines += "${strings.shareReportConfidenceLabel}: ${localizeDigits("$confidencePct%", language)}"

        if (actions.isNotEmpty()) {
            lines += ""
            lines += "${strings.shareReportActionsLabel}:"
            actions.forEachIndexed { index, step ->
                lines += localizeDigits("${index + 1}. $step", language)
            }
        }
    } else if (report.looksHealthy) {
        lines += "${strings.shareReportDiseaseLabel}: ${strings.offlineHealthyLikelyBadge}"
        lines += "${strings.shareReportConfidenceLabel}: ${localizeDigits("${report.confidencePercent}%", language)}"
    }

    lines += ""
    lines += strings.shareReportSafetyFooter
    return lines.joinToString("\n")
}

/**
 * Opens Android's standard share sheet with the prepared diagnosis text report.
 */
fun launchShareDiagnosisIntent(
    context: Context,
    text: String,
    chooserTitle: String
): Boolean {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return runCatching {
        context.startActivity(chooser)
    }.isSuccess
}
