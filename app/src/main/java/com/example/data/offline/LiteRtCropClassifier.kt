package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.LiteRtException
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

data class ClassifierClassMeta(
    val index: Int,
    val guideId: String,
    val cropType: CropType,
    val labelEn: String,
    val labelBn: String,
    val scientificName: String,
    val healthStatus: HealthStatus
)

data class ClassifierLabelsConfig(
    val modelAsset: String = DEFAULT_MODEL_ASSET,
    val inputSize: Int = DEFAULT_INPUT_SIZE,
    val normMean: Float = DEFAULT_NORM_MEAN,
    val normStd: Float = DEFAULT_NORM_STD,
    val temperature: Float = 1.0f,
    val classes: List<ClassifierClassMeta> = emptyList()
) {
    companion object {
        const val DEFAULT_MODEL_ASSET = "crop_disease_classifier.tflite"
        const val DEFAULT_LABELS_ASSET = "crop_disease_labels.json"
        const val DEFAULT_INPUT_SIZE = 224
        const val DEFAULT_NORM_MEAN = 127.5f
        const val DEFAULT_NORM_STD = 127.5f
    }
}

data class LiteRtPrediction(
    val meta: ClassifierClassMeta,
    val probability: Float,
    val confidencePercent: Int
)

data class LiteRtClassificationOutput(
    val top3: List<LiteRtPrediction>,
    val calibratedTemperature: Float
)

/**
 * Offline LiteRT [CompiledModel] crop-disease classifier with temperature-scaled top-3 probabilities.
 *
 * Uses `com.google.ai.edge.litert.*` exclusively (zero `org.tensorflow.lite.*` imports).
 * All CompiledModel creation, execution, and disposal run on a single-thread background executor.
 * When no `.tflite` model asset is bundled yet, [classify] returns `null` cleanly so callers can
 * fall back to the existing HSV heuristic with a "rough check" badge.
 */
class LiteRtCropClassifier(
    private val context: Context?
) : AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "LiteRtCropClassifier").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    @Volatile
    private var model: CompiledModel? = null
    private val inputBuffers = mutableListOf<TensorBuffer>()
    private val outputBuffers = mutableListOf<TensorBuffer>()
    private var initialized = false
    private var modelUnavailable = false
    private var cachedConfig: ClassifierLabelsConfig? = null

    fun isModelAssetAvailable(): Boolean {
        val appCtx = context?.applicationContext ?: return false
        val config = loadLabelsConfig(appCtx) ?: return false
        return hasAsset(appCtx, config.modelAsset)
    }

    suspend fun classify(
        bitmap: Bitmap,
        cropFilter: CropType = CropType.AUTO,
        temperatureOverride: Float? = null
    ): LiteRtClassificationOutput? {
        val appCtx = context?.applicationContext ?: return null
        val config = loadLabelsConfig(appCtx) ?: return null
        if (config.classes.isEmpty()) return null

        val inputPixels = withContext(kotlinx.coroutines.Dispatchers.Default) {
            preprocessBitmapRgb(
                bitmap = bitmap,
                inputSize = config.inputSize,
                mean = config.normMean,
                std = config.normStd
            )
        }

        return withContext(dispatcher) {
            if (!ensureLoadedOnWorker(appCtx, config)) {
                return@withContext null
            }
            val activeModel = model ?: return@withContext null
            if (inputBuffers.isEmpty() || outputBuffers.isEmpty()) {
                return@withContext null
            }
            try {
                inputBuffers[0].writeFloat(inputPixels)
                activeModel.run(inputBuffers, outputBuffers)
                val rawScores = outputBuffers[0].readFloat()
                val temp = (temperatureOverride ?: config.temperature).coerceIn(0.1f, 10.0f)
                val top3 = rankTopKPredictions(
                    scores = rawScores,
                    config = config,
                    temperatureOverride = temp,
                    cropFilter = cropFilter,
                    topK = 3
                )
                if (top3.isEmpty()) null else LiteRtClassificationOutput(top3, temp)
            } catch (e: LiteRtException) {
                Log.w(TAG, "LiteRT inference failed, falling back to heuristic", e)
                null
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected LiteRT inference failure", e)
                null
            }
        }
    }

    private fun ensureLoadedOnWorker(appCtx: Context, config: ClassifierLabelsConfig): Boolean {
        if (initialized) return model != null
        if (modelUnavailable) return false
        initialized = true
        if (!hasAsset(appCtx, config.modelAsset)) {
            modelUnavailable = true
            return false
        }
        return try {
            val loadedModel = CompiledModel.create(
                appCtx.assets,
                config.modelAsset,
                CompiledModel.Options(Accelerator.CPU),
                sharedEnvironment
            )
            val inBufs = loadedModel.createInputBuffers()
            val outBufs = loadedModel.createOutputBuffers()
            val expectedFloats = config.inputSize * config.inputSize * 3
            if (inBufs.isEmpty() || outBufs.isEmpty()) {
                (inBufs + outBufs).forEach { it.close() }
                loadedModel.close()
                modelUnavailable = true
                return false
            }
            // One warm-up pass inside worker initialization
            inBufs[0].writeFloat(FloatArray(expectedFloats))
            loadedModel.run(inBufs, outBufs)
            outBufs[0].readFloat()

            model = loadedModel
            inputBuffers.addAll(inBufs)
            outputBuffers.addAll(outBufs)
            true
        } catch (e: Throwable) {
            Log.w(TAG, "LiteRT model unavailable (${config.modelAsset}); heuristic fallback active", e)
            closeBuffersAndModel()
            modelUnavailable = true
            false
        }
    }

    private fun loadLabelsConfig(appCtx: Context): ClassifierLabelsConfig? {
        cachedConfig?.let { return it }
        val loaded = runCatching {
            appCtx.assets.open(ClassifierLabelsConfig.DEFAULT_LABELS_ASSET)
                .bufferedReader()
                .use { it.readText() }
        }.getOrNull()?.let(::parseLabelsConfig)
        if (loaded != null) {
            cachedConfig = loaded
        }
        return loaded
    }

    private fun hasAsset(appCtx: Context, assetName: String): Boolean = runCatching {
        appCtx.assets.open(assetName).use { true }
    }.getOrDefault(false)

    private fun closeBuffersAndModel() {
        (inputBuffers + outputBuffers).forEach { buf ->
            runCatching { buf.close() }
        }
        inputBuffers.clear()
        outputBuffers.clear()
        runCatching { model?.close() }
        model = null
    }

    override fun close() {
        executor.execute {
            closeBuffersAndModel()
        }
        executor.shutdown()
    }

    companion object {
        private const val TAG = "LiteRtCropClassifier"
        private val sharedEnvironment by lazy { Environment.create() }

        fun parseLabelsConfig(jsonText: String): ClassifierLabelsConfig? {
            if (jsonText.isBlank()) return null
            return runCatching {
                val root = JSONObject(jsonText)
                val classesArr = root.optJSONArray("classes") ?: return null
                val classes = buildList {
                    for (i in 0 until classesArr.length()) {
                        val obj = classesArr.optJSONObject(i) ?: continue
                        val guideId = obj.optString("guideId").trim()
                        if (guideId.isEmpty()) continue
                        add(
                            ClassifierClassMeta(
                                index = obj.optInt("index", i),
                                guideId = guideId,
                                cropType = CropType.fromWire(obj.optString("cropType", "AUTO")),
                                labelEn = obj.optString("labelEn", guideId).trim(),
                                labelBn = obj.optString("labelBn", guideId).trim(),
                                scientificName = obj.optString("scientificName", "").trim(),
                                healthStatus = HealthStatus.fromWire(obj.optString("healthStatus", "MILD"))
                            )
                        )
                    }
                }
                ClassifierLabelsConfig(
                    modelAsset = root.optString("modelAsset", ClassifierLabelsConfig.DEFAULT_MODEL_ASSET)
                        .ifBlank { ClassifierLabelsConfig.DEFAULT_MODEL_ASSET },
                    inputSize = root.optInt("inputSize", ClassifierLabelsConfig.DEFAULT_INPUT_SIZE)
                        .coerceIn(64, 512),
                    normMean = root.optDouble("normMean", ClassifierLabelsConfig.DEFAULT_NORM_MEAN.toDouble())
                        .toFloat(),
                    normStd = root.optDouble("normStd", ClassifierLabelsConfig.DEFAULT_NORM_STD.toDouble())
                        .toFloat()
                        .takeIf { it > 1e-4f } ?: ClassifierLabelsConfig.DEFAULT_NORM_STD,
                    temperature = root.optDouble("temperature", 1.0).toFloat().coerceIn(0.1f, 10.0f),
                    classes = classes
                )
            }.getOrNull()
        }

        /**
         * Applies temperature scaling `(logit / temperature)` and numerically stable softmax.
         */
        fun calibratedSoftmax(logits: FloatArray, temperature: Float = 1.0f): FloatArray {
            if (logits.isEmpty()) return FloatArray(0)
            val t = temperature.coerceIn(0.1f, 10.0f)
            val scaled = FloatArray(logits.size)
            var maxVal = Float.NEGATIVE_INFINITY
            for (i in logits.indices) {
                val v = logits[i] / t
                scaled[i] = v
                if (v > maxVal) maxVal = v
            }
            var sumExp = 0.0
            val exps = DoubleArray(logits.size)
            for (i in scaled.indices) {
                val e = exp((scaled[i] - maxVal).toDouble())
                exps[i] = e
                sumExp += e
            }
            val denom = sumExp.takeIf { it > 0.0 } ?: 1.0
            return FloatArray(logits.size) { i -> (exps[i] / denom).toFloat() }
        }

        /**
         * Ranks top-K calibrated predictions from raw model output scores (auto-detecting whether
         * the model emits logits or already-normalized probabilities, and applying temperature scaling).
         */
        fun rankTopKPredictions(
            scores: FloatArray,
            config: ClassifierLabelsConfig,
            temperatureOverride: Float? = null,
            cropFilter: CropType = CropType.AUTO,
            topK: Int = 3
        ): List<LiteRtPrediction> {
            if (scores.isEmpty() || config.classes.isEmpty()) return emptyList()
            val temp = (temperatureOverride ?: config.temperature).coerceIn(0.1f, 10.0f)
            val count = minOf(scores.size, config.classes.size)
            val sliced = scores.copyOf(count)

            val sum = sliced.sum()
            val looksLikeProbabilities = sliced.all { it in 0f..1f } && abs(sum - 1f) < 0.05f
            val calibrated = if (looksLikeProbabilities && abs(temp - 1.0f) < 0.01f) {
                sliced
            } else if (looksLikeProbabilities) {
                // Convert probabilities to log-probs before applying temperature scaling
                val logProbs = FloatArray(count) { i ->
                    ln(sliced[i].coerceAtLeast(1e-7f))
                }
                calibratedSoftmax(logProbs, temp)
            } else {
                calibratedSoftmax(sliced, temp)
            }

            val candidates = config.classes.take(count).mapIndexed { idx, meta ->
                val p = calibrated[idx].coerceIn(0f, 1f)
                LiteRtPrediction(
                    meta = meta,
                    probability = p,
                    confidencePercent = (p * 100f).roundToInt().coerceIn(0, 100)
                )
            }

            val filtered = if (cropFilter != CropType.AUTO) {
                candidates.filter {
                    it.meta.cropType == cropFilter || it.meta.healthStatus == HealthStatus.HEALTHY
                }.ifEmpty { candidates }
            } else {
                candidates
            }

            // Re-normalize over filtered crop candidates when crop filter narrowed the space
            val totalFilteredProb = filtered.sumOf { it.probability.toDouble() }.toFloat()
            val normalized = if (cropFilter != CropType.AUTO && totalFilteredProb > 1e-4f) {
                filtered.map { pred ->
                    val renorm = (pred.probability / totalFilteredProb).coerceIn(0f, 1f)
                    pred.copy(
                        probability = renorm,
                        confidencePercent = (renorm * 100f).roundToInt().coerceIn(0, 100)
                    )
                }
            } else {
                filtered
            }

            return normalized
                .sortedByDescending { it.probability }
                .take(topK.coerceIn(1, 5))
        }

        fun preprocessBitmapRgb(
            bitmap: Bitmap,
            inputSize: Int = ClassifierLabelsConfig.DEFAULT_INPUT_SIZE,
            mean: Float = ClassifierLabelsConfig.DEFAULT_NORM_MEAN,
            std: Float = ClassifierLabelsConfig.DEFAULT_NORM_STD
        ): FloatArray {
            val safeSize = inputSize.coerceIn(32, 512)
            val scaledRaw = if (bitmap.width == safeSize && bitmap.height == safeSize) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, safeSize, safeSize, true)
            }
            val argbBitmap = if (scaledRaw.config == Bitmap.Config.ARGB_8888) {
                scaledRaw
            } else {
                scaledRaw.copy(Bitmap.Config.ARGB_8888, false) ?: scaledRaw
            }

            val pixels = IntArray(safeSize * safeSize)
            argbBitmap.getPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
            if (argbBitmap !== scaledRaw && argbBitmap !== bitmap) argbBitmap.recycle()
            if (scaledRaw !== bitmap) scaledRaw.recycle()

            val safeStd = if (abs(std) < 1e-4f) 1f else std
            val out = FloatArray(pixels.size * 3)
            for (i in pixels.indices) {
                val p = pixels[i]
                out[i * 3] = (((p ushr 16) and 0xFF) - mean) / safeStd
                out[i * 3 + 1] = (((p ushr 8) and 0xFF) - mean) / safeStd
                out[i * 3 + 2] = ((p and 0xFF) - mean) / safeStd
            }
            return out
        }
    }
}
