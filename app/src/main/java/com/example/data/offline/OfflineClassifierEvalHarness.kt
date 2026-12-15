package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import java.io.File

data class ClassifierEvalSample(
    val labelId: String,
    val cropType: CropType,
    val bitmap: Bitmap
)

data class ClassifierClassMetrics(
    val labelId: String,
    val total: Int,
    val top1Hits: Int,
    val top3Hits: Int
) {
    val top1Accuracy: Float
        get() = if (total == 0) 0f else top1Hits.toFloat() / total.toFloat()

    val top3Accuracy: Float
        get() = if (total == 0) 0f else top3Hits.toFloat() / total.toFloat()
}

data class ClassifierEvalReport(
    val totalSamples: Int,
    val overallTop1Accuracy: Float,
    val overallTop3Accuracy: Float,
    val usedLiteRtModel: Boolean,
    val perClass: List<ClassifierClassMetrics>
)

/**
 * Debug-only evaluation harness computing per-class Top-1 and Top-3 accuracy across labeled
 * validation samples (from `<externalFilesDir>/eval_samples/<labelId>/sample.jpg` or built-in
 * synthetic leaf patterns).
 */
object OfflineClassifierEvalHarness {

    suspend fun runEvaluation(
        context: Context,
        customSamples: List<ClassifierEvalSample>? = null
    ): ClassifierEvalReport {
        val samples = customSamples?.takeIf { it.isNotEmpty() }
            ?: loadExternalSamples(context).ifEmpty { buildBuiltInValidationSamples() }

        val analyzer = OfflineCropAnalyzer(context)
        val totalByClass = linkedMapOf<String, Int>()
        val top1ByClass = linkedMapOf<String, Int>()
        val top3ByClass = linkedMapOf<String, Int>()
        var usedMlAny = false

        try {
            for (sample in samples) {
                val report = analyzer.analyze(
                    bitmap = sample.bitmap,
                    cropType = sample.cropType
                )
                if (report.usedMlClassifier) {
                    usedMlAny = true
                }

                val predictedIds: List<String> = if (report.mlTopPredictions.isNotEmpty()) {
                    report.mlTopPredictions.map { it.meta.guideId }.take(3)
                } else {
                    buildHeuristicTop3Ids(report, sample.cropType, context)
                }

                val expected = sample.labelId.trim().lowercase()
                totalByClass[sample.labelId] = (totalByClass[sample.labelId] ?: 0) + 1
                if (predictedIds.firstOrNull()?.lowercase() == expected) {
                    top1ByClass[sample.labelId] = (top1ByClass[sample.labelId] ?: 0) + 1
                }
                if (predictedIds.take(3).any { it.lowercase() == expected }) {
                    top3ByClass[sample.labelId] = (top3ByClass[sample.labelId] ?: 0) + 1
                }
            }
        } finally {
            analyzer.close()
        }

        val perClass = totalByClass.keys.map { label ->
            val n = totalByClass[label] ?: 0
            ClassifierClassMetrics(
                labelId = label,
                total = n,
                top1Hits = top1ByClass[label] ?: 0,
                top3Hits = top3ByClass[label] ?: 0
            )
        }
        val totalSamples = perClass.sumOf { it.total }
        val totalTop1 = perClass.sumOf { it.top1Hits }
        val totalTop3 = perClass.sumOf { it.top3Hits }
        return ClassifierEvalReport(
            totalSamples = totalSamples,
            overallTop1Accuracy = if (totalSamples == 0) 0f else totalTop1.toFloat() / totalSamples,
            overallTop3Accuracy = if (totalSamples == 0) 0f else totalTop3.toFloat() / totalSamples,
            usedLiteRtModel = usedMlAny,
            perClass = perClass
        )
    }

    private fun buildHeuristicTop3Ids(
        report: OfflinePreliminaryReport,
        cropType: CropType,
        context: Context
    ): List<String> {
        if (report.looksHealthy || report.primaryDiagnosis?.healthStatus == HealthStatus.HEALTHY) {
            return listOf("healthy_leaf")
        }
        val primaryId = report.primaryMatch?.id
        val altTitles = report.primaryDiagnosis?.alternativeDiseasesEn.orEmpty()
        val catalog = DiseaseKnowledgeCatalog.loadEntries(context)
            .filter { cropType == CropType.AUTO || it.cropType == cropType }
        val altIds = altTitles.mapNotNull { title ->
            catalog.firstOrNull { it.titleEn.equals(title, ignoreCase = true) }?.id
        }
        return (listOfNotNull(primaryId) + altIds).distinct().take(3)
    }

    private fun loadExternalSamples(context: Context): List<ClassifierEvalSample> {
        val root = context.getExternalFilesDir("eval_samples") ?: return emptyList()
        if (!root.isDirectory) return emptyList()
        val catalogById = DiseaseKnowledgeCatalog.loadEntries(context).associateBy { it.id }
        val loaded = mutableListOf<ClassifierEvalSample>()
        root.listFiles()?.filter { it.isDirectory }?.forEach { classDir ->
            val labelId = classDir.name
            val crop = catalogById[labelId]?.cropType ?: CropType.AUTO
            classDir.listFiles()?.filter {
                it.isFile && (it.name.endsWith(".jpg", true) || it.name.endsWith(".png", true))
            }?.take(20)?.forEach { imgFile ->
                val bmp = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return@forEach
                loaded += ClassifierEvalSample(labelId = labelId, cropType = crop, bitmap = bmp)
            }
        }
        return loaded
    }

    fun buildBuiltInValidationSamples(): List<ClassifierEvalSample> = listOf(
        ClassifierEvalSample(
            labelId = "healthy_leaf",
            cropType = CropType.RICE,
            bitmap = solidPatternBitmap(Color.rgb(42, 138, 56), Color.rgb(58, 160, 72))
        ),
        ClassifierEvalSample(
            labelId = "rice_blast",
            cropType = CropType.RICE,
            bitmap = lesionPatternBitmap(
                bg = Color.rgb(65, 132, 62),
                spot = Color.rgb(112, 64, 34)
            )
        ),
        ClassifierEvalSample(
            labelId = "rice_tungro",
            cropType = CropType.RICE,
            bitmap = solidPatternBitmap(Color.rgb(214, 184, 54), Color.rgb(192, 166, 48))
        ),
        ClassifierEvalSample(
            labelId = "cucurbit_mildew",
            cropType = CropType.VEGETABLES,
            bitmap = lesionPatternBitmap(
                bg = Color.rgb(74, 135, 68),
                spot = Color.rgb(218, 222, 212)
            )
        )
    )

    private fun solidPatternBitmap(c1: Int, c2: Int): Bitmap {
        val size = 96
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if ((x / 8 + y / 8) % 2 == 0) c1 else c2
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun lesionPatternBitmap(bg: Int, spot: Int): Bitmap {
        val size = 96
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val isSpot = (x in 16..78) && (y in 16..78) && ((x / 6 + y / 6) % 2 == 0)
                pixels[y * size + x] = if (isSpot) spot else bg
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
