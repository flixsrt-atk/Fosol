package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.offline.OfflinePreliminaryReport
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import java.io.File
import java.io.FileOutputStream

fun buildShareDiagnosisText(
    scan: ScanRecord,
    strings: UiStrings,
    language: AppLanguage
): String = buildString {
    appendLine(strings.shareReportHeader)
    appendLine()
    val cropHeader = buildString {
        append("${strings.shareReportCropLabel}: ${scan.cropDisplayName}")
        if (!scan.cropVariety.isNullOrBlank()) append(" (${scan.cropVariety})")
        if (!scan.farmName.isNullOrBlank()) append(" • ${scan.farmName}")
    }
    appendLine(cropHeader)
    appendLine("${strings.shareReportDiseaseLabel}: ${scan.diseaseName}")
    appendLine("${strings.shareReportStatusLabel}: ${scan.statusEnum().label(strings)}")
    if (scan.confidencePercent > 0) {
        appendLine("${strings.shareReportConfidenceLabel}: ${localizeDigits("${scan.confidencePercent}%", language)}")
    }
    if (scan.summary.isNotBlank()) {
        appendLine()
        appendLine("${strings.shareReportSummaryLabel}: ${scan.summary}")
    }
    val actions = scan.immediateActions.filter { it.isNotBlank() }.take(3)
    if (actions.isNotEmpty()) {
        appendLine()
        appendLine("${strings.shareReportActionsLabel}:")
        actions.forEachIndexed { idx, step ->
            appendLine("${localizeDigits((idx + 1).toString(), language)}. $step")
        }
    }
    val products = scan.parsedVerifiedRecommendedProducts()
    if (products.isNotEmpty()) {
        appendLine()
        appendLine("${strings.shareReportProductsLabel}:")
        products.take(3).forEach { prod ->
            val details = listOfNotNull(
                prod.title.takeIf { it.isNotBlank() },
                prod.doseGuide.takeIf { it.isNotBlank() }
            ).joinToString(" - ")
            if (details.isNotBlank()) appendLine("• $details")
        }
    }
    appendLine()
    append(strings.shareReportSafetyFooter)
}

fun buildShareOfflineReportText(
    report: OfflinePreliminaryReport,
    cropType: CropType,
    farmName: String?,
    strings: UiStrings,
    language: AppLanguage
): String = buildString {
    appendLine(strings.shareReportHeader)
    appendLine(strings.shareOfflinePreliminaryNote)
    appendLine()
    val cropLine = buildString {
        append("${strings.shareReportCropLabel}: ${cropType.label(strings)}")
        if (!report.cropVariety.isNullOrBlank()) append(" (${report.cropVariety})")
        if (!farmName.isNullOrBlank()) append(" • $farmName")
    }
    appendLine(cropLine)
    appendLine("${strings.shareReportConfidenceLabel}: ${localizeDigits("${report.confidencePercent}%", language)}")
    val primaryGuide = report.primaryMatch
    if (primaryGuide != null) {
        val diseaseTitle = if (language == AppLanguage.BANGLA) primaryGuide.titleBn else primaryGuide.titleEn
        val controlAdvice = if (language == AppLanguage.BANGLA) primaryGuide.controlBn else primaryGuide.controlEn
        appendLine("${strings.shareReportDiseaseLabel}: $diseaseTitle")
        if (controlAdvice.isNotBlank()) {
            appendLine()
            appendLine("${strings.shareReportActionsLabel}: $controlAdvice")
        }
    }
    appendLine()
    append(strings.shareReportSafetyFooter)
}

fun launchShareDiagnosisIntent(
    context: Context,
    text: String,
    chooserTitle: String
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

object ShareReportBuilder {
    fun renderReportCardBitmap(
        scan: ScanRecord,
        strings: UiStrings,
        language: AppLanguage,
        context: Context? = null
    ): Bitmap {
        val width = 1080
        val padding = 64
        val contentWidth = width - padding * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B4332")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cropPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val diseasePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B4332")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 30f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 24f
        }

        val diseaseTitle = scan.diseaseName.ifBlank { scan.cropDisplayName }
        val diseaseLayout = StaticLayout.Builder.obtain(
            diseaseTitle,
            0,
            diseaseTitle.length,
            diseasePaint,
            contentWidth
        ).build()

        val steps = scan.immediateActions.filter { it.isNotBlank() }.take(3)
            .ifEmpty { listOf(scan.summary.ifBlank { strings.resultAgronomistDefault }) }
        val stepLayouts = steps.mapIndexed { idx, step ->
            val numbered = "${localizeDigits((idx + 1).toString(), language)}. $step"
            StaticLayout.Builder.obtain(numbered, 0, numbered.length, bodyPaint, contentWidth - 40)
                .setLineSpacing(6f, 1f)
                .build()
        }

        val safetyLayout = StaticLayout.Builder.obtain(
            strings.resultSafetyLine,
            0,
            strings.resultSafetyLine.length,
            footerPaint,
            contentWidth
        ).build()

        val stepsHeight = stepLayouts.sumOf { it.height + 24 }
        val totalHeight = (360 + diseaseLayout.height + stepsHeight + safetyLayout.height + 160)
            .coerceIn(760, 1900)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#F5F7F2"))

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8F3DC")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 132f, headerBgPaint)
        canvas.drawText(strings.appTitle, padding.toFloat(), 66f, titlePaint)
        canvas.drawText(strings.appSubtitle, padding.toFloat(), 106f, footerPaint)

        var y = 186f
        canvas.drawText(scan.cropDisplayName, padding.toFloat(), y, cropPaint)
        y += 28f

        val (pillBg, pillTextColor, severityIconRes) = when (scan.statusEnum()) {
            HealthStatus.HEALTHY -> Triple(Color.parseColor("#DCFCE7"), Color.parseColor("#166534"), AppIcons.CheckCircleRes)
            HealthStatus.MILD -> Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#92400E"), AppIcons.AlertTriangleRes)
            HealthStatus.SEVERE -> Triple(Color.parseColor("#FEE2E2"), Color.parseColor("#991B1B"), AppIcons.AlertCircleRes)
        }
        val severityLabel = scan.statusEnum().label(strings)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillTextColor
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val drawable = context?.let { ctx -> ContextCompat.getDrawable(ctx, severityIconRes)?.mutate() }
        val iconSize = if (drawable != null) 30 else 0
        val iconGap = if (drawable != null) 10f else 0f
        val badgeWidth = badgeTextPaint.measureText(severityLabel) + 48f + iconSize + iconGap
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }
        canvas.drawRoundRect(
            RectF(padding.toFloat(), y, padding.toFloat() + badgeWidth, y + 54f),
            27f,
            27f,
            pillPaint
        )
        if (drawable != null) {
            drawable.setTint(pillTextColor)
            val iconLeft = padding + 20
            val iconTop = (y + (54f - iconSize) / 2f).toInt()
            drawable.setBounds(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            drawable.draw(canvas)
        }
        val textStartX = if (drawable != null) padding + 20f + iconSize + iconGap else padding + 24f
        canvas.drawText(severityLabel, textStartX, y + 37f, badgeTextPaint)
        y += 86f

        canvas.save()
        canvas.translate(padding.toFloat(), y)
        diseaseLayout.draw(canvas)
        canvas.restore()
        y += diseaseLayout.height + 36f

        canvas.drawText(strings.resultWhatToDoNowTitle, padding.toFloat(), y, sectionTitlePaint)
        y += 28f

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardTop = y
        val cardBottom = y + stepsHeight + 24f
        canvas.drawRoundRect(
            RectF(padding.toFloat(), cardTop, (width - padding).toFloat(), cardBottom),
            24f,
            24f,
            cardPaint
        )
        y += 24f
        stepLayouts.forEach { layout ->
            canvas.save()
            canvas.translate(padding + 20f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 24f
        }
        y = cardBottom + 36f

        canvas.save()
        canvas.translate(padding.toFloat(), y)
        safetyLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    fun writeSharedReportPng(
        context: Context,
        scan: ScanRecord,
        strings: UiStrings,
        language: AppLanguage
    ): Uri? = runCatching {
        val bitmap = renderReportCardBitmap(scan, strings, language, context = context)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "crop_diagnosis_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()

    fun shareDiagnosisReportCard(
        context: Context,
        scan: ScanRecord,
        strings: UiStrings,
        language: AppLanguage
    ) {
        val textSummary = buildShareDiagnosisText(scan, strings, language)
        val imageUri = writeSharedReportPng(context, scan, strings, language)
        val intent = if (imageUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                putExtra(Intent.EXTRA_TEXT, textSummary)
                putExtra(Intent.EXTRA_SUBJECT, "${strings.appTitle} - ${scan.cropDisplayName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, textSummary)
                putExtra(Intent.EXTRA_SUBJECT, "${strings.appTitle} - ${scan.cropDisplayName}")
            }
        }
        runCatching {
            val chooser = Intent.createChooser(intent, strings.shareDiagnosisChooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
