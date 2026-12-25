package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import com.example.BuildConfig
import com.example.data.firebase.AiExecutionPath
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.firebase.ScanDiagnosticsTracker
import com.example.data.firebase.ScanImageSource
import com.example.data.firebase.currentAppCheckMode
import com.example.data.firebase.verifyLimitedUseAppCheckToken
import com.example.data.firebase.warmUpAppCheck
import com.example.data.location.LocationPrivacy
import com.example.data.location.NearbyContextReport
import com.example.data.model.BeforeAfterComparisonResult
import com.example.data.model.CandidateDisease
import com.example.data.model.CropDiagnosisResult
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TranslatedScanContent
import com.example.analytics.AnalyticsEvents
import com.example.data.offline.AiProductRecommendationInput
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.DiagnosisTrustEvaluator
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.offline.ImageQualityAnalyzer
import com.example.data.offline.ImageQualityStatus
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.google.firebase.Firebase
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.TemplateGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.AudioRecordInitializationFailedException
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.FirebaseAIOnDeviceInvalidRequestException
import com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException
import com.google.firebase.ai.type.FirebaseAIOnDeviceUnknownException
import com.google.firebase.ai.type.FirebaseAutoFunctionException
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.InvalidStateException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceConnectionHandshakeFailedException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.SessionAlreadyReceivingException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLException

private const val TAG = "CropAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CHAT_PRIMARY_TIMEOUT_MS = 25_000L
private const val CHAT_FALLBACK_TIMEOUT_MS = 35_000L
private const val TRANSLATION_PRIMARY_TIMEOUT_MS = 15_000L
private const val TRANSLATION_FALLBACK_TIMEOUT_MS = 22_000L
private const val PLANT_CHECK_TIMEOUT_MS = 6_500L
private const val AUTO_RETRY_BACKOFF_MS = 600L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b4(?:[013-9]\\d|2[0-8])\\b")
private val AUTH_HTTP_STATUS_REGEX = Regex("\\b401\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "try again later"
)

class AuthExpiredException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class PlantCheckResult(
    val isPlant: Boolean,
    val confidencePercent: Int = 100,
    val detectedObject: String = "",
    val usedOnlineCheck: Boolean = false
)

internal enum class StructuredTaskType {
    DIAGNOSIS,
    COMPARISON,
    TRANSLATION,
    PLANT_CHECK
}

internal interface AiExecutionClient {
    suspend fun generateDirectJson(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        task: StructuredTaskType,
        prompt: Content
    ): String

    fun generateDirectStream(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        prompt: String
    ): Flow<String>

    suspend fun generateTemplateText(
        templateId: String,
        inputs: Map<String, Any>
    ): String

    fun generateTemplateStream(
        templateId: String,
        inputs: Map<String, Any>
    ): Flow<String>
}

private data class ModelCacheKey(
    val modelName: String,
    val thinkingLevel: ThinkingLevel,
    val task: StructuredTaskType?
)

internal fun sanitizePromptInput(raw: String?, maxLength: Int): String {
    if (raw.isNullOrBlank() || maxLength <= 0) return ""
    val cleaned = buildString(raw.length) {
        for (ch in raw) {
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> append(' ')
                ch.isISOControl() -> Unit
                ch == '"' -> append('\'')
                else -> append(ch)
            }
        }
    }
    return cleaned
        .replace("{{", "(")
        .replace("}}", ")")
        .replace("<|", "<")
        .replace("|>", ">")
        .replace("---", "-")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
        .take(maxLength)
}

internal fun safeThinkingLevelForModel(modelName: String, desired: ThinkingLevel): ThinkingLevel {
    val lower = modelName.trim().lowercase()
    return when {
        lower.contains("flash-lite") -> desired
        lower.contains("nano-banana") -> if (desired == ThinkingLevel.LOW) ThinkingLevel.MINIMAL else desired
        else -> if (desired == ThinkingLevel.MINIMAL) ThinkingLevel.LOW else desired
    }
}

internal suspend fun <T> executeWithExponentialBackoff(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 800L,
    factor: Double = 2.0,
    maxDelayMs: Long = 6_000L,
    isRetryable: (Exception) -> Boolean,
    delayFn: suspend (Long) -> Unit = { delay(it) },
    block: suspend (attempt: Int) -> T
): T {
    val safeMaxAttempts = maxAttempts.coerceAtLeast(1)
    var currentDelayMs = initialDelayMs.coerceAtLeast(0L)
    var lastError: Exception? = null
    for (attempt in 1..safeMaxAttempts) {
        try {
            return block(attempt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            lastError = e
            val shouldRetry = attempt < safeMaxAttempts && isRetryable(e)
            if (!shouldRetry) {
                throw e
            }
            if (currentDelayMs > 0L) {
                delayFn(currentDelayMs)
            }
            currentDelayMs = (currentDelayMs * factor).toLong().coerceAtMost(maxDelayMs)
        }
    }
    throw lastError ?: IllegalStateException("Retry loop exhausted without exception")
}

@OptIn(PublicPreviewAPI::class)
private class FirebaseAiExecutionClient(
    private val diagnosisSchema: Schema,
    private val comparisonSchema: Schema,
    private val translationSchema: Schema,
    private val plantCheckSchema: Schema
) : AiExecutionClient {

    private val firebaseAi: FirebaseAI by lazy {
        Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )
    }

    private val templateModel: TemplateGenerativeModel by lazy {
        firebaseAi.templateGenerativeModel()
    }

    private val cachedModels = ConcurrentHashMap<ModelCacheKey, GenerativeModel>()

    private fun getOrCreateStructuredModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        task: StructuredTaskType
    ): GenerativeModel {
        val safeLevel = safeThinkingLevelForModel(modelName, thinkingLevel)
        val key = ModelCacheKey(modelName, safeLevel, task)
        return cachedModels.getOrPut(key) {
            val schema = when (task) {
                StructuredTaskType.DIAGNOSIS -> diagnosisSchema
                StructuredTaskType.COMPARISON -> comparisonSchema
                StructuredTaskType.TRANSLATION -> translationSchema
                StructuredTaskType.PLANT_CHECK -> plantCheckSchema
            }
            val temp = when (task) {
                StructuredTaskType.TRANSLATION, StructuredTaskType.PLANT_CHECK -> 0.1f
                else -> 0.2f
            }
            val maxTokens = if (task == StructuredTaskType.PLANT_CHECK) 256 else 4096
            firebaseAi.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    temperature = temp
                    maxOutputTokens = maxTokens
                    thinkingConfig = thinkingConfig {
                        this.thinkingLevel = safeLevel
                    }
                }
            )
        }
    }

    private fun getOrCreateChatModel(
        modelName: String,
        thinkingLevel: ThinkingLevel
    ): GenerativeModel {
        val safeLevel = safeThinkingLevelForModel(modelName, thinkingLevel)
        val key = ModelCacheKey(modelName, safeLevel, null)
        return cachedModels.getOrPut(key) {
            firebaseAi.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    temperature = 0.35f
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig {
                        this.thinkingLevel = safeLevel
                    }
                }
            )
        }
    }

    override suspend fun generateDirectJson(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        task: StructuredTaskType,
        prompt: Content
    ): String {
        val model = getOrCreateStructuredModel(modelName, thinkingLevel, task)
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString().also {
            if (it.isBlank()) throw IllegalStateException("Empty AI response from $modelName")
        }
    }

    override fun generateDirectStream(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        prompt: String
    ): Flow<String> = flow {
        val model = getOrCreateChatModel(modelName, thinkingLevel)
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                emit(accumulated.toString())
            }
        }
    }

    override suspend fun generateTemplateText(
        templateId: String,
        inputs: Map<String, Any>
    ): String {
        val buffer = StringBuilder()
        templateModel.generateContentStream(templateId, inputs).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString().also {
            if (it.isBlank()) throw IllegalStateException("Empty response from template $templateId")
        }
    }

    override fun generateTemplateStream(
        templateId: String,
        inputs: Map<String, Any>
    ): Flow<String> = flow {
        val accumulated = StringBuilder()
        templateModel.generateContentStream(templateId, inputs).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                emit(accumulated.toString())
            }
        }
    }
}

private data class AttemptExecutionTrace(
    var modelUsed: String = "",
    var executionPath: AiExecutionPath = AiExecutionPath.NOT_STARTED,
    val limitedUseTokenUsed: Boolean = true,
    var lastAppCheckStatus: AppCheckTokenStatus? = null
)

class CropAiRepository internal constructor(
    private val appContext: Context?,
    private val aiClientOverride: AiExecutionClient?,
    private val remoteConfigProvider: () -> RemoteConfigSnapshot,
    private val appCheckVerifier: suspend (Context?, Boolean) -> AppCheckTokenStatus,
    private val authRefresher: suspend () -> Boolean,
    private val delayFn: suspend (Long) -> Unit = { delay(it) }
) {
    constructor(appContext: Context? = null) : this(
        appContext = appContext,
        aiClientOverride = null,
        remoteConfigProvider = { RemoteConfigRepository.shared().current() },
        // Each AI request gets an uncached single-use token inside Firebase.ai(useLimitedUseAppCheckTokens = true);
        // recovery checks mint a fresh single-use token rather than reading cached standard tokens.
        appCheckVerifier = { ctx, _ -> verifyLimitedUseAppCheckToken(ctx) },
        authRefresher = {
            runCatching {
                val user = Firebase.auth.currentUser ?: return@runCatching false
                user.getIdToken(true).await()
                true
            }.getOrDefault(false)
        },
        delayFn = { delay(it) }
    )

    @Volatile
    private var lastObservedTokenStatus: AppCheckTokenStatus? = null

    private val aiClient: AiExecutionClient by lazy {
        aiClientOverride ?: FirebaseAiExecutionClient(
            diagnosisSchema = diagnosisSchema,
            comparisonSchema = beforeAfterComparisonSchema,
            translationSchema = translationSchema,
            plantCheckSchema = plantCheckSchema
        )
    }

    suspend fun warmUpAppCheckIfReady() {
        val ctx = appContext ?: return
        warmUpAppCheck(ctx)
    }

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "detectedCropCategory" to Schema.enumeration(
                values = listOf(
                    "AUTO", "RICE", "WHEAT", "POTATO", "CHILI",
                    "VEGETABLES", "JUTE", "MANGO", "BANANA", "FLOWER", "OTHER"
                ),
                description = "Best matching category for the actual plant, fruit, crop, or flower visible in the photo"
            ),
            "detectedCropName" to Schema.string(
                description = "Exact common name of the crop, fruit, vegetable, or flower visible in the photo in requested language (e.g., ধান (Rice), গম (Wheat), গোলাপ ফুল (Rose))"
            ),
            "plantOverview" to Schema.string(
                description = "2-3 concise sentences about what plant/crop/flower this is, its botanical origin or native region, and cultivation/uses (especially rich for flowers or unfamiliar plants)"
            ),
            "diseaseName" to Schema.string(description = "Common disease name or Healthy Plant/Leaf/Flower verdict in requested language"),
            "scientificName" to Schema.string(description = "Scientific pathogen name if diseased, or plant species Latin name if healthy"),
            "detectedVariety" to Schema.string(description = "Confirmed or auto-detected variety, cultivar, color/flower type, or growth stage visible in photo, or empty string if uncertain"),
            "healthStatus" to Schema.enumeration(
                values = listOf("HEALTHY", "MILD", "SEVERE"),
                description = "Overall triage severity"
            ),
            "confidencePercent" to Schema.integer(description = "Integer confidence between 0 and 100"),
            "recoveryProbability" to Schema.integer(description = "Estimated integer probability of plant recovery (0 to 100) assuming recommended care is followed; use 90-100 for HEALTHY plants"),
            "summary" to Schema.string(description = "2-3 simple farmer/gardener-friendly sentences explaining what was found"),
            "symptoms" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 visual symptoms or key identifying plant traits observed in the photo"
            ),
            "immediateActions" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 clear, practical immediate care or treatment steps"
            ),
            "preventionTips" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 preventive hygiene or ongoing care steps"
            ),
            "agronomistNote" to Schema.string(description = "Short note on when to contact a local agriculture officer or horticulturist"),
            "nearbySolutionsAdvisory" to Schema.string(
                description = "2-3 practical sentences on getting lab/field verification from the local Upazila Agriculture Office (DAE) or consulting licensed agro dealers. Do not invent specific pesticide brand dosages or waiting periods."
            ),
            "imageIssue" to Schema.enumeration(
                values = listOf("NONE", "NOT_A_PLANT", "TOO_BLURRY", "TOO_DARK", "TOO_FAR", "GLARE"),
                description = "Photo quality assessment: NONE if foliage/symptoms are clear; otherwise NOT_A_PLANT, TOO_BLURRY, TOO_DARK, TOO_FAR, or GLARE"
            ),
            "candidateDiseases" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Alternative disease or condition name in requested language"),
                        "scientificName" to Schema.string(description = "Latin pathogen/pest name if applicable, else empty string"),
                        "confidencePercent" to Schema.integer(description = "Estimated integer likelihood 0-100"),
                        "distinguishingHint" to Schema.string(description = "1 short sentence on how to tell this condition apart from the top finding")
                    ),
                    optionalProperties = listOf("scientificName", "distinguishingHint")
                ),
                description = "Up to 3 differential/alternative diagnoses if uncertain, or empty array when highly clear"
            ),
            "recommendedProducts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Exact allowlist id from the approved products allowlist provided in the prompt"),
                        "doseNote" to Schema.string(description = "Concise dose guidance aligned with the allowlist entry"),
                        "preHarvestIntervalDays" to Schema.integer(description = "Pre-harvest waiting period in days from the allowlist entry"),
                        "protectiveGear" to Schema.string(description = "Required protective gear note (e.g., gloves, mask)")
                    ),
                    optionalProperties = listOf("doseNote", "preHarvestIntervalDays", "protectiveGear")
                ),
                description = "Up to 3 approved inputs chosen ONLY by exact id from the allowlist provided in the prompt, or empty array if healthy/unsure"
            ),
            "recommendedProductQueries" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 short keywords for problem/disease matching against the local DAE-verified whitelist (do not invent brand doses)"
            )
        ),
        optionalProperties = listOf("candidateDiseases", "recommendedProducts", "recommendedProductQueries")
    )

    private val beforeAfterComparisonSchema = Schema.obj(
        properties = mapOf(
            "recoveryProbability" to Schema.integer(
                description = "Realistic updated plant recovery probability percentage from 0 to 100 comparing the original Before photo (first image) with the After follow-up photo (second image)"
            ),
            "comparisonSummary" to Schema.string(
                description = "2-3 concise, farmer-friendly sentences summarizing visual recovery, lesion reduction or spread, and next care step"
            ),
            "observedDifferences" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 short bullet differences observed between Before and After photos"
            )
        )
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "cropDisplayName" to Schema.string(description = "Translated common name of the crop or plant"),
            "cropVariety" to Schema.string(description = "Translated crop variety, or empty string if blank"),
            "plantOverview" to Schema.string(description = "Translated plant overview and botanical origin, or empty string if blank"),
            "diseaseName" to Schema.string(description = "Translated disease or verdict name"),
            "summary" to Schema.string(description = "Translated concise farmer-friendly diagnosis summary"),
            "symptoms" to Schema.array(items = Schema.string(), description = "Translated visual symptoms list"),
            "immediateActions" to Schema.array(items = Schema.string(), description = "Translated immediate actions list"),
            "preventionTips" to Schema.array(items = Schema.string(), description = "Translated prevention tips list"),
            "nearbySummary" to Schema.string(description = "Translated local agro-solution advisory, or empty string if blank"),
            "agronomistNote" to Schema.string(description = "Translated agronomist referral note, or empty string if blank"),
            "comparisonSummary" to Schema.string(description = "Translated Before/After comparison summary, or empty string if blank"),
            "observedDifferences" to Schema.array(items = Schema.string(), description = "Translated list of observed Before/After differences"),
            "followUpQuestion" to Schema.string(description = "Translated follow-up Q&A question, or empty string if blank"),
            "followUpAnswer" to Schema.string(description = "Translated follow-up Q&A answer, or empty string if blank"),
            "candidateDiseases" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "scientificName" to Schema.string(),
                        "confidencePercent" to Schema.integer(),
                        "distinguishingHint" to Schema.string()
                    ),
                    optionalProperties = listOf("scientificName", "distinguishingHint")
                ),
                description = "Translated candidate disease names and hints, preserving order and scientificName/confidencePercent"
            ),
            "recommendedProducts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(),
                        "title" to Schema.string(),
                        "doseGuide" to Schema.string(),
                        "waitingPeriod" to Schema.string(),
                        "protectiveGear" to Schema.string()
                    ),
                    optionalProperties = listOf("doseGuide", "waitingPeriod", "protectiveGear")
                ),
                description = "Translated recommended product display fields, preserving id values"
            )
        ),
        optionalProperties = listOf(
            "cropVariety",
            "plantOverview",
            "nearbySummary",
            "agronomistNote",
            "comparisonSummary",
            "observedDifferences",
            "followUpQuestion",
            "followUpAnswer",
            "candidateDiseases",
            "recommendedProducts"
        )
    )

    private val plantCheckSchema = Schema.obj(
        properties = mapOf(
            "isPlant" to Schema.boolean(
                description = "True only if the photo clearly shows a real plant, crop, leaf, stem, root, seed, fruit, vegetable, flower, herb, or seedling (including diseased or harvested produce). False for people, animals, clothes (even green clothes), food plates/cooked meals, buildings, rooms, vehicles, screenshots/text, furniture, tools, or non-plant objects."
            ),
            "confidencePercent" to Schema.integer(
                description = "Integer confidence between 0 and 100"
            ),
            "detectedObject" to Schema.string(
                description = "Very short 1-3 word common name of what is mainly visible in the photo in the requested language"
            )
        ),
        optionalProperties = listOf("detectedObject")
    )

    /**
     * Lightweight, fast vision pre-check that runs immediately after capturing or selecting a photo
     * to verify whether the image contains a real plant/crop before full diagnosis.
     * Returns null on transient errors or timeouts so callers can fall back gracefully to on-device checks.
     */
    suspend fun checkIsPlant(
        bitmap: Bitmap,
        language: AppLanguage
    ): PlantCheckResult? = withContext(Dispatchers.IO) {
        try {
            val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 384)
            val langInstruction = if (language == AppLanguage.BANGLA) {
                "Write detectedObject in simple Bangla (1-3 words)."
            } else {
                "Write detectedObject in simple English (1-3 words)."
            }
            val promptText = """
                Decide quickly if this photo clearly contains a real plant, crop, leaf, stem, seed, root, fruit, vegetable, flower, herb, or seedling (including diseased, yellowing, dry, or harvested plants/produce).
                Set isPlant = false for people/selfies, animals, clothes (even green fabric), walls, furniture, vehicles, electronics, screenshots, text/documents, cooked food plates, empty sky/floor, or other non-plant objects.
                $langInstruction
            """.trimIndent()
            val requestContent = content {
                image(scaledBitmap)
                text(promptText)
            }
            val rc = remoteConfigProvider()
            val rawJson = withTimeout(PLANT_CHECK_TIMEOUT_MS) {
                aiClient.generateDirectJson(
                    modelName = rc.aiFallbackModel,
                    thinkingLevel = ThinkingLevel.MINIMAL,
                    task = StructuredTaskType.PLANT_CHECK,
                    prompt = requestContent
                )
            }
            val json = JSONObject(extractJsonObjectText(rawJson))
            val isPlant = json.optBoolean("isPlant", true)
            val confidence = json.optInt("confidencePercent", 80).coerceIn(0, 100)
            val detected = sanitizePromptInput(json.optString("detectedObject", ""), maxLength = 60)
            PlantCheckResult(
                isPlant = isPlant,
                confidencePercent = confidence,
                detectedObject = detected,
                usedOnlineCheck = true
            )
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                Log.d(TAG, "Plant pre-check timed out; falling back to local check")
                null
            } else {
                throw ce
            }
        } catch (e: Exception) {
            Log.d(TAG, "Plant pre-check skipped (${e.javaClass.simpleName}: ${e.message})")
            null
        }
    }

    suspend fun diagnoseCropImage(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        language: AppLanguage,
        nearbyContext: NearbyContextReport? = null,
        locationLabelHint: String? = null,
        parentScan: ScanRecord? = null,
        farmContext: FarmRecord? = null,
        imageSource: ScanImageSource = ScanImageSource.UNKNOWN,
        isOnlineHint: Boolean? = null
    ): Result<CropDiagnosisResult> {
        val trace = AttemptExecutionTrace(limitedUseTokenUsed = true)
        var encodedJpegBytes = 0L
        return try {
            val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 800)
            val jpegBytes = withContext(Dispatchers.Default) {
                encodeBitmapToJpegBytes(scaledBitmap)
            }
            encodedJpegBytes = jpegBytes.size.toLong()
            val cropContext = buildCropContextDescription(cropType)
            val cleanVariety = sanitizePromptInput(cropVariety, maxLength = 100).ifBlank { null }
            val cleanNotes = sanitizePromptInput(farmerNotes, maxLength = 240).ifBlank { null }
            val catalogMatches = DiseaseKnowledgeCatalog.findTopMatches(
                context = appContext,
                cropType = cropType,
                farmerNotes = cleanNotes,
                maxEntries = 3
            )
            val catalogReferenceBlock = DiseaseKnowledgeCatalog.formatGroundingReferenceBlock(catalogMatches)
            val allowedProductsBlock = ApprovedProductCatalog.buildPromptAllowlistBlock(
                context = appContext,
                cropType = cropType,
                language = language
            )
            val varietyInstruction = if (cropType == CropType.AUTO) {
                "AI Lens auto-detection is active: no crop or variety was pre-selected. Inspect every visual detail (petals, stamens, leaf venation, panicle vs. spike, fruit/pod shape) to identify the exact species, cultivar/type in detectedVariety, exact common name in detectedCropName, category in detectedCropCategory, and rich origin + plant info in plantOverview."
            } else if (cleanVariety != null) {
                "Farmer-specified crop variety / sub-type: \"$cleanVariety\". Factor this cultivar into your advice if it matches the photo, and confirm/refine it in detectedVariety."
            } else {
                "Crop variety / sub-type was set to Auto-detect. Inspect the photo carefully and populate detectedVariety with the likely sub-type, cultivar, or growth stage visible."
            }
            val accuracyInstruction = if (cropType == CropType.AUTO) {
                """
                Mode: ZERO-SELECTION AI LENS (Google Lens-style plant, crop, fruit & flower identifier).
                Identify ANY plant, field crop, fruit, vegetable, or unknown flower shown in the image:
                - Fill detectedCropName with the exact plant/flower/crop name (include English + Bangla name naturally if in Bangla mode).
                - Fill detectedCropCategory using FLOWER for ornamental/wild flowers, VEGETABLES for vegetables, MANGO/BANANA for orchard fruits, RICE/WHEAT/POTATO/CHILI/JUTE as appropriate, or OTHER for unlisted species. Never leave detectedCropCategory as AUTO when a plant is visible.
                - Fill plantOverview with 2-3 rich, accurate sentences covering botanical origin / native region, what the plant is, and practical growing/care facts in Bangladesh.
                - Assess healthStatus (HEALTHY if thriving, MILD/SEVERE if diseased/pest-damaged) and give practical care steps.
                """.trimIndent()
            } else {
                """
                Farmer's suggested category: $cropContext.
                CRITICAL BOTANICAL ACCURACY RULE:
                - Inspect the actual visual morphology FIRST (leaf width, ligule/auricles, rice drooping branching panicles vs. wheat compact erect bearded spikes/awns, broad leaves, fruits, or flowers).
                - NEVER blindly repeat the farmer's hint if the photo shows a DIFFERENT plant! Specifically, NEVER confuse Rice (ধান) with Wheat (গম) or Wheat (গম) with Rice (ধান).
                - Always set detectedCropCategory and detectedCropName to what is ACTUALLY visible in the photo, and include 1-2 helpful sentences in plantOverview (origin & crop identity).
                """.trimIndent()
            }
            val notesInstruction = if (cleanNotes != null) {
                "Additional context provided by the user: \"$cleanNotes\". Incorporate this observation into your diagnosis and immediateActions."
            } else {
                ""
            }
            val locLabel = (nearbyContext?.locationLabel ?: locationLabelHint)?.trim()?.takeIf { it.isNotBlank() }
            val coarseLocationForAi = LocationPrivacy.formatCoarseLocationForAi(
                locationLabel = locLabel,
                latitude = nearbyContext?.latitude,
                longitude = nearbyContext?.longitude
            )
            val agroPlacesText = nearbyContext?.nearbyAgroPlaces.orEmpty()
                .take(3)
                .joinToString("; ") { it.substringBefore('|').trim() }
            val locationInstruction = buildString {
                if (coarseLocationForAi.isNotBlank()) {
                    appendLine("Nearby Coarse Location Context (exact GPS hidden): $coarseLocationForAi (Bangladesh).")
                } else {
                    appendLine("Nearby Location Context: Exact GPS hidden; give general Bangladesh Upazila-level guidance.")
                }
                if (agroPlacesText.isNotBlank()) {
                    appendLine("Mapped nearby markets / agro / agriculture offices: $agroPlacesText.")
                }
                append("Populate nearbySolutionsAdvisory with practical guidance on consulting an approved Upazila agro dealer or getting verification from the local Upazila Agriculture Office (DAE / উপসহকারী কৃষি কর্মকর্তা). NEVER invent shop names, commercial chemical brand dosages, or pre-harvest waiting periods.")
            }
            val langInstruction = if (language == AppLanguage.BANGLA) {
                "Respond strictly in natural, easy-to-understand Bangla (বাংলা) suitable for Bangladeshi farmers and gardeners (except scientificName in Latin and allowlist id strings). Keep sentences clear and practical."
            } else {
                "Respond in clear, simple English suitable for Bangladeshi farmers and gardeners (except scientificName in Latin)."
            }

            val followUpInstruction = if (parentScan != null) {
                val prevSymptoms = parentScan.symptoms.take(4).joinToString("; ").ifBlank { "none recorded" }
                val prevRecovery = parentScan.recoveryProbability?.let { "$it%" } ?: "not previously scored"
                """
                FOLLOW-UP RE-SCAN MODE:
                This photo is a follow-up check compared to an earlier scan of the same plant/plot:
                - Previous crop/plant: ${parentScan.cropDisplayName} (${parentScan.cropType})
                - Previous finding: ${parentScan.diseaseName} | Severity: ${parentScan.healthStatus} | Previous recovery probability: $prevRecovery
                - Previous symptoms: $prevSymptoms
                - Previous summary: ${parentScan.summary}
                Compare current foliage/lesions with the earlier baseline. Clearly mention in summary whether the plant is healing, stable, or spreading, and provide an updated realistic recoveryProbability (0-100).
                """.trimIndent()
            } else {
                ""
            }

            val farmInstruction = if (farmContext != null) {
                val ageDays = farmContext.plantingDateEpochMs?.let { plantedMs ->
                    ((System.currentTimeMillis() - plantedMs) / 86_400_000L).takeIf { it >= 0L }
                }
                val harvestDays = farmContext.expectedHarvestDateEpochMs?.let { harvestMs ->
                    ((harvestMs - System.currentTimeMillis()) / 86_400_000L)
                }
                buildString {
                    appendLine("Farm Plot Context:")
                    appendLine("- Growth Stage: ${farmContext.growthStage}")
                    if (ageDays != null) appendLine("- Crop Age Since Planting: ~$ageDays days")
                    if (harvestDays != null && harvestDays >= 0) {
                        appendLine("- Days Until Expected Harvest: ~$harvestDays days (STRICTLY flag any pre-harvest interval / PHI conflicts)")
                    }
                    if (farmContext.areaValue != null && !farmContext.areaUnit.isNullOrBlank()) {
                        appendLine("- Plot Area: ${farmContext.areaValue} ${farmContext.areaUnit}")
                    }
                }.trim()
            } else {
                ""
            }

            val prompt = """
                You are an expert Bangladeshi botanist, plant pathologist, and field agronomist aligned with BRRI (Bangladesh Rice Research Institute), BARI (Bangladesh Agricultural Research Institute), and DAE crop manuals.
                Analyze the provided photo for Bangladesh's climate and growing conditions.
                $accuracyInstruction
                $varietyInstruction
                $farmInstruction
                $notesInstruction
                $followUpInstruction
                $locationInstruction

                GROUNDED CATALOG REFERENCES (match symptoms carefully; use as reference only if consistent with the photo):
                $catalogReferenceBlock

                APPROVED CHEMICAL/INPUT ALLOWLIST (name chemicals ONLY by exact id in recommendedProducts; NEVER invent brand names, doses, or waiting days):
                $allowedProductsBlock

                SAFETY & GROUNDING RULES:
                1. Inspect photo quality first: set imageIssue to NONE only if leaves/symptoms are clearly visible. If not a plant or non-living object, set imageIssue to NOT_A_PLANT, set recoveryProbability to null, lower confidencePercent (< 45), and advise retaking a clear daylight photo of a plant. If too blurry/dark/far/glare, set TOO_BLURRY, TOO_DARK, TOO_FAR, or GLARE, lower confidencePercent (< 45), and advise retaking a clear daylight photo.
                2. In immediateActions, ALWAYS list cultural, sanitation, drainage, airflow, and Integrated Pest Management (IPM) steps FIRST before any chemical option.
                3. If diagnosis is not 100% certain, populate candidateDiseases with up to 3 plausible differential conditions and a short distinguishingHint for each.
                4. Name chemicals in recommendedProducts ONLY using an exact id from the APPROVED CHEMICAL/INPUT ALLOWLIST above; if none fits or plant is HEALTHY, leave recommendedProducts empty and advise consulting the nearest Upazila Agriculture Office (DAE).
                $langInstruction
            """.trimIndent()

            val requestContent = content {
                image(scaledBitmap)
                text(prompt)
            }

            val rcSnapshot = remoteConfigProvider()
            val jsonText = executeStructuredWithTemplatesAndResilience(
                task = StructuredTaskType.DIAGNOSIS,
                templateId = rcSnapshot.aiTemplateDiagnosis,
                rcSnapshot = rcSnapshot,
                language = language,
                trace = trace,
                templateInputsProvider = {
                    mapOf(
                        "imageBase64" to Base64.encodeToString(jpegBytes, Base64.NO_WRAP),
                        "cropMode" to if (cropType == CropType.AUTO) "AI_LENS" else "MANUAL",
                        "cropContext" to cropContext,
                        "cropVariety" to cleanVariety.orEmpty(),
                        "farmerNotes" to cleanNotes.orEmpty(),
                        "locationLabel" to coarseLocationForAi,
                        "nearbyPlaces" to agroPlacesText,
                        "followUpContext" to followUpInstruction,
                        "catalogReferences" to catalogReferenceBlock,
                        "allowedProducts" to allowedProductsBlock,
                        "responseLanguage" to if (language == AppLanguage.BANGLA) "Bangla (বাংলা)" else "English"
                    )
                },
                requestContent = requestContent,
                primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
            )

            val json = JSONObject(extractJsonObjectText(jsonText))

            val parsedCategory = CropType.fromWire(json.optString("detectedCropCategory", ""))
            val resolvedCategory = when {
                parsedCategory != CropType.AUTO -> parsedCategory
                cropType != CropType.AUTO -> cropType
                else -> CropType.OTHER
            }

            val parsedStatus = HealthStatus.fromWire(json.optString("healthStatus", "MILD"))
            val parsedDiseaseName = json.optString("diseaseName").ifBlank {
                if (language == AppLanguage.BANGLA) "প্রাথমিক পর্যবেক্ষণ" else "Initial Observation"
            }
            val detectedCropNameText = json.optString("detectedCropName", "").trim()
            val parsedScientific = json.optString("scientificName", "")
            val parsedConfidence = json.optInt("confidencePercent", 75).coerceIn(0, 100)
            val parsedIssue = ImageIssue.fromWire(json.optString("imageIssue", "NONE"))
            val qualityResult = withContext(Dispatchers.Default) {
                ImageQualityAnalyzer.analyzeBitmap(
                    bitmap = bitmap,
                    config = rcSnapshot.toImageQualityConfig()
                )
            }
            val rawEffectiveIssue = when {
                parsedIssue != ImageIssue.NONE -> parsedIssue
                qualityResult.status == ImageQualityStatus.POOR -> qualityResult.toPrimaryImageIssue()
                else -> ImageIssue.NONE
            }
            val isNotPlant = rawEffectiveIssue == ImageIssue.NOT_A_PLANT ||
                com.example.data.model.ScanRecord.isNonPlantText(detectedCropNameText) ||
                com.example.data.model.ScanRecord.isNonPlantText(parsedDiseaseName)
            val effectiveIssue = if (isNotPlant) ImageIssue.NOT_A_PLANT else rawEffectiveIssue

            val rawRecovery = if (json.has("recoveryProbability") && !json.isNull("recoveryProbability")) {
                json.optInt("recoveryProbability", -1)
            } else {
                -1
            }
            val resolvedRecovery = if (isNotPlant) {
                null
            } else if (rawRecovery in 0..100) {
                rawRecovery
            } else {
                when (parsedStatus) {
                    HealthStatus.HEALTHY -> 95
                    HealthStatus.MILD -> 72
                    HealthStatus.SEVERE -> 42
                }
            }
            val parsedCandidates = parseCandidateDiseases(json.optJSONArray("candidateDiseases"))
            val aiRecommendedProducts = parseRecommendedProductInputs(json.optJSONArray("recommendedProducts"))
            val productQueries = json.optJSONArray("recommendedProductQueries").toStringList(limit = 5)
            val whitelistedProducts = ApprovedProductCatalog.validateAndResolveProducts(
                context = appContext,
                cropType = resolvedCategory,
                diseaseName = parsedDiseaseName,
                scientificName = parsedScientific,
                aiRecommendedProducts = aiRecommendedProducts,
                aiSuggestedQueries = productQueries,
                healthStatus = parsedStatus,
                imageIssue = effectiveIssue,
                language = language
            )
            val diseaseKnownForCrop = DiseaseKnowledgeCatalog.isDiseaseListedForCrop(
                context = appContext,
                cropType = resolvedCategory,
                diseaseName = parsedDiseaseName,
                scientificName = parsedScientific,
                healthStatus = parsedStatus
            )
            val trustAssessment = DiagnosisTrustEvaluator.evaluateTrustDetailed(
                confidencePercent = parsedConfidence,
                imageIssue = effectiveIssue,
                candidateDiseases = parsedCandidates,
                highMin = rcSnapshot.trustHighMin,
                mediumMin = rcSnapshot.trustMediumMin,
                candidateGapMin = rcSnapshot.trustCandidateGapMin,
                qualityStatus = qualityResult.status,
                diseaseKnownForCrop = diseaseKnownForCrop
            )
            AnalyticsEvents.logTrustEvaluated(
                trustLevel = trustAssessment.trustLevel.wireName,
                confidencePercent = parsedConfidence,
                candidateGap = trustAssessment.topCandidateGap,
                qualityStatus = qualityResult.status.name,
                knownInCatalog = diseaseKnownForCrop,
                downgradeCount = trustAssessment.downgradeReasons.size
            )

            val result = CropDiagnosisResult(
                detectedCropCategory = resolvedCategory,
                detectedCropName = json.optString("detectedCropName", "").trim(),
                plantOverview = json.optString("plantOverview", "").trim(),
                diseaseName = parsedDiseaseName,
                scientificName = parsedScientific,
                detectedVariety = json.optString("detectedVariety", "").ifBlank { cleanVariety.orEmpty() },
                healthStatus = parsedStatus,
                confidencePercent = parsedConfidence,
                recoveryProbability = resolvedRecovery,
                summary = json.optString("summary", ""),
                symptoms = json.optJSONArray("symptoms").toStringList(limit = 6),
                immediateActions = json.optJSONArray("immediateActions").toStringList(limit = 6),
                preventionTips = json.optJSONArray("preventionTips").toStringList(limit = 6),
                agronomistNote = json.optString("agronomistNote", ""),
                nearbySolutionsAdvisory = json.optString("nearbySolutionsAdvisory", "").trim(),
                imageIssue = effectiveIssue,
                trustLevel = trustAssessment.trustLevel,
                candidateDiseases = parsedCandidates,
                recommendedProducts = whitelistedProducts,
                qualityResult = qualityResult
            )
            Result.success(result)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            val friendlyMsg = resolveUserFacingErrorMessage(e, language, trace.lastAppCheckStatus)
            recordDiagnosisFailure(
                throwable = e,
                trace = trace,
                imageSizeBytes = encodedJpegBytes,
                source = imageSource,
                isOnlineHint = isOnlineHint,
                localizedErrorShown = friendlyMsg
            )
            Result.failure(Exception(friendlyMsg, e))
        } catch (e: AuthExpiredException) {
            recordDiagnosisFailure(
                throwable = e,
                trace = trace,
                imageSizeBytes = encodedJpegBytes,
                source = imageSource,
                isOnlineHint = isOnlineHint,
                localizedErrorShown = e.message
            )
            Result.failure(e)
        } catch (oom: OutOfMemoryError) {
            val wrapped = IllegalStateException("OutOfMemoryError during AI diagnosis preparation", oom)
            val friendlyMsg = resolveUserFacingErrorMessage(wrapped, language, trace.lastAppCheckStatus)
            recordDiagnosisFailure(
                throwable = wrapped,
                trace = trace,
                imageSizeBytes = encodedJpegBytes,
                source = imageSource,
                isOnlineHint = isOnlineHint,
                localizedErrorShown = friendlyMsg
            )
            Result.failure(Exception(friendlyMsg, wrapped))
        } catch (e: Exception) {
            if (isAuthExpiredError(e)) {
                val authEx = AuthExpiredException(mapAuthExpiredMessage(language), e)
                recordDiagnosisFailure(
                    throwable = authEx,
                    trace = trace,
                    imageSizeBytes = encodedJpegBytes,
                    source = imageSource,
                    isOnlineHint = isOnlineHint,
                    localizedErrorShown = authEx.message
                )
                Result.failure(authEx)
            } else {
                val friendlyMsg = resolveUserFacingErrorMessage(e, language, trace.lastAppCheckStatus)
                recordDiagnosisFailure(
                    throwable = e,
                    trace = trace,
                    imageSizeBytes = encodedJpegBytes,
                    source = imageSource,
                    isOnlineHint = isOnlineHint,
                    localizedErrorShown = friendlyMsg
                )
                Result.failure(Exception(friendlyMsg, e))
            }
        }
    }

    suspend fun compareBeforeAfterImages(
        originalBitmap: Bitmap,
        actualAfterBitmap: Bitmap,
        scan: ScanRecord,
        language: AppLanguage
    ): Result<BeforeAfterComparisonResult> {
        if (scan.isNonPlant()) {
            return Result.failure(
                IllegalArgumentException(
                    if (language == AppLanguage.BANGLA) {
                        "এটি কোনো গাছের ছবি নয় - তাই পুনরুদ্ধারের অনুমান করা হয়নি।"
                    } else {
                        "No plant detected - recovery estimation is only available for plants."
                    }
                )
            )
        }
        return try {
            val scaledBefore = scaleBitmapForAi(originalBitmap, maxDim = 800)
            val scaledAfter = scaleBitmapForAi(actualAfterBitmap, maxDim = 800)
            val langInstruction = if (language == AppLanguage.BANGLA) {
                "Respond strictly in clear, practical Bangla (বাংলা) suitable for Bangladeshi farmers and gardeners."
            } else {
                "Respond in clear, simple English suitable for Bangladeshi farmers and gardeners."
            }
            val prevRecovery = scan.recoveryProbability?.let { "$it%" } ?: "unknown"
            val prompt = """
                You are an expert Bangladeshi plant pathologist comparing TWO photos of the same plant/plot over time:
                - FIRST IMAGE: Before (Original diagnosis: ${scan.diseaseName}, crop: ${scan.cropDisplayName}, initial status: ${scan.healthStatus}, previous recovery estimate: $prevRecovery).
                - SECOND IMAGE: After (Follow-up photo uploaded by the user).

                Carefully compare leaf color, lesion spread/drying, necrosis, new healthy shoots, and wilting between the FIRST and SECOND images.
                - If the second photo shows healthier green leaves or healing spots, estimate a higher recoveryProbability (e.g., 70-95).
                - If disease spread, necrosis, or wilting worsened, estimate a lower recoveryProbability (e.g., 20-55) and explain clearly.
                - List up to 4 specific visual differences in observedDifferences.
                $langInstruction
            """.trimIndent()

            val requestContent = content {
                image(scaledBefore)
                image(scaledAfter)
                text(prompt)
            }

            val rcSnapshot = remoteConfigProvider()
            val trace = AttemptExecutionTrace(limitedUseTokenUsed = true)
            val jsonText = executeStructuredWithTemplatesAndResilience(
                task = StructuredTaskType.COMPARISON,
                templateId = rcSnapshot.aiTemplateComparison,
                rcSnapshot = rcSnapshot,
                language = language,
                trace = trace,
                templateInputsProvider = {
                    mapOf(
                        "beforeImageBase64" to encodeBitmapToBase64(scaledBefore),
                        "afterImageBase64" to encodeBitmapToBase64(scaledAfter),
                        "cropDisplayName" to scan.cropDisplayName,
                        "diseaseName" to scan.diseaseName,
                        "healthStatus" to scan.healthStatus,
                        "previousRecovery" to prevRecovery,
                        "responseLanguage" to if (language == AppLanguage.BANGLA) "Bangla (বাংলা)" else "English"
                    )
                },
                requestContent = requestContent,
                primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
            )

            val json = JSONObject(extractJsonObjectText(jsonText))
            val prob = json.optInt("recoveryProbability", 65).coerceIn(0, 100)
            val summary = json.optString("comparisonSummary", "").trim().ifBlank {
                if (language == AppLanguage.BANGLA) {
                    "আগের ও পরবর্তী ছবির তুলনায় সুস্থ হওয়ার সম্ভাবনা প্রায় $prob%।"
                } else {
                    "Based on Before vs. After comparison, estimated recovery probability is $prob%."
                }
            }
            val diffs = json.optJSONArray("observedDifferences").toStringList(limit = 4)
            Result.success(
                BeforeAfterComparisonResult(
                    recoveryProbability = prob,
                    comparisonSummary = summary,
                    observedDifferences = diffs
                )
            )
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Result.failure(Exception(resolveUserFacingErrorMessage(e, language), e))
        } catch (e: AuthExpiredException) {
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Before/After comparison failed (${e.javaClass.name})", e)
            if (isAuthExpiredError(e)) {
                Result.failure(AuthExpiredException(mapAuthExpiredMessage(language), e))
            } else {
                Result.failure(Exception(resolveUserFacingErrorMessage(e, language), e))
            }
        }
    }

    private suspend fun executeStructuredWithTemplatesAndResilience(
        task: StructuredTaskType,
        templateId: String,
        rcSnapshot: RemoteConfigSnapshot,
        language: AppLanguage,
        templateInputsProvider: () -> Map<String, Any>,
        requestContent: Content,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        trace: AttemptExecutionTrace? = null
    ): String {
        if (rcSnapshot.aiUseTemplates && templateId.isNotBlank()) {
            trace?.modelUsed = "template:$templateId"
            trace?.executionPath = AiExecutionPath.TEMPLATE
            try {
                val inputs = templateInputsProvider()
                val text = withTimeout(primaryTimeoutMs) {
                    aiClient.generateTemplateText(templateId, inputs)
                }
                val normalized = extractJsonObjectText(text)
                if (normalized.isNotBlank()) {
                    JSONObject(normalized)
                    return normalized
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Prompt template $templateId timed out; falling back to direct model", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAppCheckTokenError(e)) {
                    throw e
                }
                if (isAuthExpiredError(e)) {
                    val retried = retryTemplateOrFailAuth(templateId, templateInputsProvider(), language, primaryTimeoutMs, e)
                    val normalizedRetry = retried?.let { extractJsonObjectText(it) }.orEmpty()
                    if (normalizedRetry.isNotBlank() && runCatching { JSONObject(normalizedRetry) }.isSuccess) {
                        return normalizedRetry
                    }
                    Log.w(TAG, "Prompt template $templateId unusable after auth refresh; falling back to direct model")
                } else {
                    Log.w(TAG, "Prompt template $templateId failed (${e.javaClass.name}: ${e.message}); falling back to direct model")
                }
            }
        }

        val primaryName = if (task == StructuredTaskType.TRANSLATION) {
            rcSnapshot.aiFallbackModel
        } else {
            rcSnapshot.aiPrimaryModel
        }
        val fallbackName = if (task == StructuredTaskType.TRANSLATION) {
            rcSnapshot.aiPrimaryModel
        } else {
            rcSnapshot.aiFallbackModel
        }
        val primaryLevel = if (task == StructuredTaskType.TRANSLATION) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val fallbackLevel = if (task == StructuredTaskType.TRANSLATION) ThinkingLevel.LOW else ThinkingLevel.MINIMAL

        return executeDirectStructuredWithFailover(
            task = task,
            primaryModelName = primaryName,
            primaryThinking = primaryLevel,
            fallbackModelName = fallbackName,
            fallbackThinking = fallbackLevel,
            requestContent = requestContent,
            language = language,
            primaryTimeoutMs = primaryTimeoutMs,
            fallbackTimeoutMs = fallbackTimeoutMs,
            trace = trace
        )
    }

    private suspend fun retryTemplateOrFailAuth(
        templateId: String,
        inputs: Map<String, Any>,
        language: AppLanguage,
        timeoutMs: Long,
        originalError: Exception
    ): String? {
        val refreshed = authRefresher()
        if (!refreshed) {
            throw AuthExpiredException(mapAuthExpiredMessage(language), originalError)
        }
        return try {
            withTimeout(timeoutMs) {
                aiClient.generateTemplateText(templateId, inputs)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Prompt template $templateId timed out after auth refresh; falling back to direct model", e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (retryErr: Exception) {
            if (isAuthExpiredError(retryErr)) {
                throw AuthExpiredException(mapAuthExpiredMessage(language), retryErr)
            }
            if (isAppCheckTokenError(retryErr)) {
                throw retryErr
            }
            Log.w(TAG, "Prompt template $templateId failed after auth refresh (${retryErr.javaClass.name}); falling back to direct model")
            null
        }
    }

    private suspend fun executeDirectStructuredWithFailover(
        task: StructuredTaskType,
        primaryModelName: String,
        primaryThinking: ThinkingLevel,
        fallbackModelName: String,
        fallbackThinking: ThinkingLevel,
        requestContent: Content,
        language: AppLanguage,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        trace: AttemptExecutionTrace? = null
    ): String {
        val maxPasses = 2 // Initial attempt (primary -> fallback) + 1 automatic transient retry with fresh App Check token
        var lastTransientError: Exception? = null

        for (pass in 1..maxPasses) {
            if (pass > 1) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Both primary and fallback failed transiently on pass 1; performing 1 automatic retry after short backoff")
                delayFn(AUTO_RETRY_BACKOFF_MS)
                val freshStatus = runCatching { appCheckVerifier(appContext, true) }.getOrNull()
                if (freshStatus != null) {
                    lastObservedTokenStatus = freshStatus
                    trace?.lastAppCheckStatus = freshStatus
                }
            }

            // Always start every user attempt on the configured primary model (no cross-attempt cooldown skip).
            var shouldTryFallback = false
            try {
                trace?.modelUsed = primaryModelName
                trace?.executionPath = AiExecutionPath.CLIENT
                return withTimeout(primaryTimeoutMs) {
                    aiClient.generateDirectJson(
                        modelName = primaryModelName,
                        thinkingLevel = primaryThinking,
                        task = task,
                        prompt = requestContent
                    )
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model $primaryModelName timed out (${primaryTimeoutMs}ms); failing over to $fallbackModelName", e)
                lastTransientError = e
                shouldTryFallback = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                when {
                    isAuthExpiredError(e) -> {
                        val refreshed = authRefresher()
                        if (!refreshed) {
                            throw AuthExpiredException(mapAuthExpiredMessage(language), e)
                        }
                        try {
                            return withTimeout(primaryTimeoutMs) {
                                aiClient.generateDirectJson(
                                    modelName = primaryModelName,
                                    thinkingLevel = primaryThinking,
                                    task = task,
                                    prompt = requestContent
                                )
                            }
                        } catch (retryErr: Exception) {
                            if (isAuthExpiredError(retryErr)) {
                                throw AuthExpiredException(mapAuthExpiredMessage(language), retryErr)
                            }
                            throw retryErr
                        }
                    }
                    isAppCheckTokenError(e) -> {
                        Log.w(TAG, "App Check rejected on $primaryModelName; minting fresh limited-use token once (no model failover)", e)
                        val tokenStatus = appCheckVerifier(appContext, true)
                        lastObservedTokenStatus = tokenStatus
                        trace?.lastAppCheckStatus = tokenStatus
                        if (!tokenStatus.validJwt) {
                            throw e
                        }
                        delayFn(450L)
                        return withTimeout(primaryTimeoutMs) {
                            aiClient.generateDirectJson(
                                modelName = primaryModelName,
                                thinkingLevel = primaryThinking,
                                task = task,
                                prompt = requestContent
                            )
                        }
                    }
                    isNonTransientClientError(e) -> {
                        // Never fail over or retry on permanent errors (permission denied, quota, invalid request, content blocked).
                        throw e
                    }
                    isTransientFailoverError(e) -> {
                        currentCoroutineContext().ensureActive()
                        Log.w(
                            TAG,
                            "Primary model $primaryModelName failed (${e.javaClass.name}); failing over inside same attempt to $fallbackModelName",
                            e
                        )
                        lastTransientError = e
                        shouldTryFallback = true
                    }
                    else -> throw e
                }
            }

            if (shouldTryFallback && fallbackModelName.isNotBlank() && fallbackModelName != primaryModelName) {
                currentCoroutineContext().ensureActive()
                try {
                    trace?.modelUsed = fallbackModelName
                    trace?.executionPath = AiExecutionPath.CLIENT
                    return withTimeout(fallbackTimeoutMs) {
                        aiClient.generateDirectJson(
                            modelName = fallbackModelName,
                            thinkingLevel = fallbackThinking,
                            task = task,
                            prompt = requestContent
                        )
                    }
                } catch (fallbackErr: CancellationException) {
                    if (fallbackErr !is TimeoutCancellationException) throw fallbackErr
                    currentCoroutineContext().ensureActive()
                    lastTransientError = fallbackErr
                    if (pass >= maxPasses) throw fallbackErr
                } catch (fallbackErr: Exception) {
                    when {
                        isAuthExpiredError(fallbackErr) -> {
                            throw AuthExpiredException(mapAuthExpiredMessage(language), fallbackErr)
                        }
                        isAppCheckTokenError(fallbackErr) -> throw fallbackErr
                        isNonTransientClientError(fallbackErr) -> throw fallbackErr
                        isTransientFailoverError(fallbackErr) -> {
                            lastTransientError = fallbackErr
                            if (pass >= maxPasses) throw fallbackErr
                        }
                        else -> throw fallbackErr
                    }
                }
            } else if (shouldTryFallback && pass >= maxPasses) {
                throw lastTransientError
            }
        }

        throw lastTransientError ?: IllegalStateException("AI request failed without details")
    }

    private fun mapAuthExpiredMessage(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) {
            "সেশন মেয়াদ শেষ হয়েছে। আবার Google দিয়ে প্রবেশ করুন।"
        } else {
            "Your session expired. Please sign in with Google again."
        }

    internal fun mapFriendlyErrorMessage(
        e: Exception,
        language: AppLanguage,
        tokenStatusOverride: AppCheckTokenStatus? = null
    ): String? = resolveUserFacingErrorMessage(
        e = e,
        language = language,
        tokenStatusOverride = tokenStatusOverride
    )

    @OptIn(PublicPreviewAPI::class)
    internal fun resolveUserFacingErrorMessage(
        e: Throwable,
        language: AppLanguage,
        tokenStatusOverride: AppCheckTokenStatus? = null
    ): String {
        val strings = stringsFor(language)
        if (isAuthExpiredError(e)) {
            return mapAuthExpiredMessage(language)
        }
        if (isAppCheckTokenError(e)) {
            val status = tokenStatusOverride ?: lastObservedTokenStatus
            val modeLabel = (status?.mode ?: currentAppCheckMode).label
            val chainText = ScanDiagnosticsTracker.extractCauseChain(e).joinToString(" | ")
            val lowerReason = (status?.failureReason.orEmpty() + " " + chainText).lowercase()
            val isPackageNotAllowed = lowerReason.contains("package name not allowed")
            val isLocalAcquisitionFailure = (status != null && !status.validJwt) || isPackageNotAllowed
            val isAttestationOrThrottle = lowerReason.contains("app attestation failed") ||
                lowerReason.contains("too many attempts") ||
                lowerReason.contains("permission_denied") ||
                lowerReason.contains("403")
            val appId = BuildConfig.APPLICATION_ID.ifBlank { "com.aistudio.applet.ogpivl" }
            return if (language == AppLanguage.BANGLA) {
                when {
                    isPackageNotAllowed ->
                        "reCAPTCHA কী-তে এই অ্যাপের প্যাকেজ নাম ($appId) অনুমোদিত নয়। Google Cloud Console → Security → reCAPTCHA Enterprise-এ Android প্যাকেজের তালিকায় '$appId' যোগ করুন।"
                    isLocalAcquisitionFailure && isAttestationOrThrottle ->
                        "নিরাপত্তা যাচাই সাময়িকভাবে প্রত্যাখ্যাত বা অপেক্ষমাণ ($modeLabel)। অ্যাপটি বন্ধ করে আবার খুলুন বা একটু পরে চেষ্টা করুন।"
                    isLocalAcquisitionFailure ->
                        "নিরাপত্তা টোকেন তৈরি করা যায়নি ($modeLabel)। ফোনে VPN বা Private DNS চালু থাকলে বন্ধ করুন, ইন্টারনেট ও সময় ঠিক আছে কিনা দেখে আবার চেষ্টা করুন।"
                    else ->
                        "Firebase App Check টোকেন সার্ভার থেকে যাচাই হয়নি ($modeLabel)। VPN বন্ধ করে আবার চেষ্টা করুন অথবা অফলাইন মোডে স্ক্যান করুন।"
                }
            } else {
                when {
                    isPackageNotAllowed ->
                        "reCAPTCHA Enterprise rejected package '$appId'. In Google Cloud Console → Security → reCAPTCHA Enterprise, configure this key as an Android key and add '$appId' to Allowed package names."
                    isLocalAcquisitionFailure && isAttestationOrThrottle ->
                        "Security attestation was rejected or throttled ($modeLabel). Force-close and reopen the app, then tap Retry."
                    isLocalAcquisitionFailure ->
                        "Could not obtain a valid security token ($modeLabel). Disable any VPN or Private DNS, verify internet and automatic date/time, then tap Retry."
                    else ->
                        "Firebase App Check rejected the security token ($modeLabel). Disable any VPN, verify device date/time, and tap Retry."
                }
            }
        }

        val chain = generateSequence(e) { it.cause }.take(12).toList()
        if (chain.any { it is OutOfMemoryError } ||
            chain.any { it.message.orEmpty().contains("outofmemory", ignoreCase = true) }
        ) {
            return strings.aiErrorOutOfMemory
        }
        if (chain.any { it is TimeoutCancellationException || it is RequestTimeoutException || it is SocketTimeoutException }) {
            return strings.aiErrorTimeout
        }
        if (chain.any { it is QuotaExceededException }) {
            return strings.aiErrorQuotaExceeded
        }
        if (chain.any { it is ContentBlockedException || it is PromptBlockedException }) {
            return strings.aiErrorContentBlocked
        }
        if (chain.any { it is ResponseStoppedException }) {
            return strings.aiErrorResponseStopped
        }
        if (chain.any { it is UnsupportedUserLocationException || it is InvalidLocationException }) {
            return strings.aiErrorUnsupportedRegion
        }
        if (chain.any {
                it is InvalidAPIKeyException ||
                    it is PermissionMissingException ||
                    it is APINotConfiguredException ||
                    it is ServiceDisabledException
            }
        ) {
            return strings.aiErrorPermissionOrConfig
        }
        if (chain.any { it is SerializationException || it is JSONException }) {
            return strings.aiErrorInvalidResponse
        }
        if (chain.any {
                it is ServiceConnectionHandshakeFailedException ||
                    it is InvalidStateException ||
                    it is SessionAlreadyReceivingException ||
                    it is AudioRecordInitializationFailedException ||
                    it is FirebaseAutoFunctionException
            }
        ) {
            return strings.aiErrorSessionReset
        }
        if (chain.any {
                it is FirebaseAIOnDeviceInvalidRequestException ||
                    it is FirebaseAIOnDeviceNotAvailableException
            }
        ) {
            return strings.aiErrorOnDeviceUnavailable
        }
        if (chain.any {
                it is UnknownHostException ||
                    it is ConnectException ||
                    it is SSLException ||
                    it is IOException
            } || isLikelyNetworkError(e)
        ) {
            return strings.aiErrorNetwork
        }
        if (chain.any { it is ServerException }) {
            return strings.aiErrorServerBusy
        }
        if (chain.any { it is UnknownException || it is FirebaseAIOnDeviceUnknownException || it is FirebaseAIException }) {
            return strings.aiErrorUnexpectedTransient
        }

        val combinedMsg = chain.joinToString(" ") { it.message.orEmpty().lowercase() }
        return when {
            "quota exceeded" in combinedMsg || "insufficient quota" in combinedMsg -> strings.aiErrorQuotaExceeded
            "permission_denied" in combinedMsg || "permission denied" in combinedMsg || "forbidden" in combinedMsg -> strings.aiErrorPermissionOrConfig
            "blocked" in combinedMsg || "safety" in combinedMsg -> strings.aiErrorContentBlocked
            "timeout" in combinedMsg || "timed out" in combinedMsg || "deadline exceeded" in combinedMsg -> strings.aiErrorTimeout
            TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMsg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in combinedMsg } -> strings.aiErrorServerBusy
            else -> strings.aiErrorUnexpectedTransient
        }
    }

    fun isLikelyNetworkError(throwable: Throwable): Boolean {
        if (isAuthExpiredError(throwable) || isAppCheckTokenError(throwable)) {
            return false
        }
        return generateSequence(throwable) { it.cause }.any { cause ->
            val name = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            cause is UnknownHostException ||
                cause is ConnectException ||
                cause is SocketTimeoutException ||
                cause is IOException ||
                name.contains("unknownhost") ||
                name.contains("connectexception") ||
                msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("network is unreachable") ||
                msg.contains("network error") ||
                msg.contains("no address associated") ||
                msg.contains("offline")
        }
    }

    @OptIn(PublicPreviewAPI::class)
    internal fun isNonTransientClientError(throwable: Throwable): Boolean {
        if (isAuthExpiredError(throwable) || isAppCheckTokenError(throwable)) return true
        return generateSequence(throwable) { it.cause }.any { cause ->
            when (cause) {
                is InvalidAPIKeyException,
                is PermissionMissingException,
                is APINotConfiguredException,
                is ServiceDisabledException,
                is UnsupportedUserLocationException,
                is InvalidLocationException,
                is PromptBlockedException,
                is ContentBlockedException,
                is ResponseStoppedException,
                is QuotaExceededException,
                is InvalidStateException,
                is SessionAlreadyReceivingException,
                is AudioRecordInitializationFailedException,
                is FirebaseAutoFunctionException,
                is FirebaseAIOnDeviceInvalidRequestException,
                is FirebaseAIOnDeviceNotAvailableException -> true
                else -> {
                    val msg = cause.message.orEmpty().lowercase()
                    NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                        msg.contains("bad request") ||
                        msg.contains("invalid argument") ||
                        msg.contains("invalid_argument") ||
                        msg.contains("permission_denied") ||
                        msg.contains("permission denied") ||
                        msg.contains("forbidden") ||
                        msg.contains("quota exceeded") ||
                        msg.contains("insufficient quota") ||
                        msg.contains("exceeded your current quota") ||
                        msg.contains("billing") ||
                        msg.contains("content blocked") ||
                        msg.contains("prompt was blocked")
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    internal fun isTransientFailoverError(throwable: Throwable): Boolean {
        if (isNonTransientClientError(throwable)) return false
        return generateSequence(throwable) { it.cause }.any { cause ->
            when (cause) {
                is TimeoutCancellationException,
                is RequestTimeoutException,
                is ServiceConnectionHandshakeFailedException,
                is SerializationException,
                is UnknownException,
                is FirebaseAIOnDeviceUnknownException,
                is ServerException,
                is IOException -> true
                else -> {
                    val name = cause.javaClass.simpleName.lowercase()
                    val msg = cause.message.orEmpty().lowercase()
                    TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg } ||
                        name.contains("serviceunavailable") ||
                        name.contains("unknownexception") ||
                        cause is Exception
                }
            }
        }
    }

    private fun recordDiagnosisFailure(
        throwable: Throwable,
        trace: AttemptExecutionTrace,
        imageSizeBytes: Long,
        source: ScanImageSource,
        isOnlineHint: Boolean?,
        localizedErrorShown: String?
    ) {
        val online = isOnlineHint ?: isDeviceOnline()
        ScanDiagnosticsTracker.recordError(
            throwable = throwable,
            online = online,
            imageSizeBytes = imageSizeBytes,
            source = source,
            modelUsed = trace.modelUsed,
            executionPath = trace.executionPath,
            limitedUseTokenUsed = trace.limitedUseTokenUsed,
            appCheckMode = (trace.lastAppCheckStatus?.mode ?: currentAppCheckMode).label,
            localizedErrorShown = localizedErrorShown
        )
    }

    private fun isDeviceOnline(): Boolean {
        val ctx = appContext ?: return true
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun askAgronomistStream(
        scan: ScanRecord,
        question: String,
        language: AppLanguage
    ): Flow<String> = flow {
        val langNote = if (language == AppLanguage.BANGLA) {
            "উত্তর সহজ, স্পষ্ট বাংলায় (বুলেট পয়েন্টসহ) দিন যাতে কৃষক ও বাগানীরা সহজে বুঝতে পারেন।"
        } else {
            "Answer in clear, concise, user-friendly English with short bullet points."
        }
        val cleanVariety = sanitizePromptInput(scan.cropVariety, maxLength = 100)
        val cleanNotes = sanitizePromptInput(scan.farmerNotes, maxLength = 240)
        val cleanQuestion = sanitizePromptInput(question, maxLength = 300).ifBlank { question.trim().take(300) }
        val varietyLine = cleanVariety.takeIf { it.isNotBlank() }?.let { "\n            - Variety/Type: $it" }.orEmpty()
        val overviewLine = scan.plantOverview?.takeIf { it.isNotBlank() }?.let { "\n            - Plant Origin/Info: $it" }.orEmpty()
        val notesLine = cleanNotes.takeIf { it.isNotBlank() }?.let { "\n            - User notes: $it" }.orEmpty()
        val prompt = """
            You are a helpful Bangladeshi botanist and field agronomist (aligned with BRRI, BARI, and Upazila DAE advisory practices) assisting a user after a plant/crop scan.
            Scan Context:
            - Plant / Crop: ${scan.cropDisplayName} (${scan.cropType})$varietyLine$overviewLine$notesLine
            - Finding: ${scan.diseaseName} (${scan.scientificName})
            - Severity: ${scan.healthStatus}
            - Summary: ${scan.summary}

            User's follow-up question: "$cleanQuestion"
            $langNote
            Always remind the user to consult a local Upazila agriculture officer (উপজেলা কৃষি অফিসার / উপসহকারী কৃষি কর্মকর্তা) before applying strong chemical pesticides.
        """.trimIndent()

        val rc = remoteConfigProvider()
        var streamCompleted = false
        var latestEmitted = ""

        if (rc.aiUseTemplates && rc.aiTemplateFollowup.isNotBlank()) {
            val inputs = mapOf(
                "cropDisplayName" to scan.cropDisplayName,
                "cropType" to scan.cropType,
                "cropVariety" to cleanVariety,
                "plantOverview" to scan.plantOverview.orEmpty(),
                "farmerNotes" to cleanNotes,
                "diseaseName" to scan.diseaseName,
                "scientificName" to scan.scientificName,
                "healthStatus" to scan.healthStatus,
                "summary" to scan.summary,
                "question" to cleanQuestion,
                "responseLanguage" to if (language == AppLanguage.BANGLA) "Bangla (বাংলা)" else "English"
            )
            try {
                withTimeout(CHAT_PRIMARY_TIMEOUT_MS) {
                    aiClient.generateTemplateStream(rc.aiTemplateFollowup, inputs).collect { accumulated ->
                        if (accumulated.isNotEmpty()) {
                            latestEmitted = accumulated
                            emit(accumulated)
                        }
                    }
                }
                streamCompleted = latestEmitted.isNotBlank()
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                if (latestEmitted.isNotBlank()) throw e
                Log.w(TAG, "Follow-up template ${rc.aiTemplateFollowup} timed out; falling back to direct chat", e)
            } catch (e: Exception) {
                if (latestEmitted.isNotBlank()) throw e
                if (isAuthExpiredError(e)) {
                    val refreshed = authRefresher()
                    if (!refreshed) {
                        throw AuthExpiredException(mapAuthExpiredMessage(language), e)
                    }
                    try {
                        withTimeout(CHAT_PRIMARY_TIMEOUT_MS) {
                            aiClient.generateTemplateStream(rc.aiTemplateFollowup, inputs).collect { accumulated ->
                                if (accumulated.isNotEmpty()) {
                                    latestEmitted = accumulated
                                    emit(accumulated)
                                }
                            }
                        }
                        streamCompleted = latestEmitted.isNotBlank()
                    } catch (retryErr: Exception) {
                        if (latestEmitted.isNotBlank()) throw retryErr
                        if (isAuthExpiredError(retryErr)) {
                            throw AuthExpiredException(mapAuthExpiredMessage(language), retryErr)
                        }
                        Log.w(TAG, "Follow-up template retry failed (${retryErr.message}); falling back to direct chat")
                    }
                } else {
                    if (isAppCheckTokenError(e)) {
                        throw Exception(mapFriendlyErrorMessage(e, language) ?: e.localizedMessage, e)
                    }
                    Log.w(TAG, "Follow-up template failed (${e.message}); falling back to direct chat")
                }
            }
        }

        if (streamCompleted) return@flow

        // Always start follow-up chat on primary model (no silent cooldown skip across attempts).
        var chatTokenStatus: AppCheckTokenStatus? = null
        try {
            withTimeout(CHAT_PRIMARY_TIMEOUT_MS) {
                aiClient.generateDirectStream(
                    modelName = rc.aiPrimaryModel,
                    thinkingLevel = ThinkingLevel.LOW,
                    prompt = prompt
                ).collect { accumulated ->
                    if (accumulated.isNotEmpty()) {
                        latestEmitted = accumulated
                        emit(accumulated)
                    }
                }
            }
            streamCompleted = latestEmitted.isNotBlank()
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (latestEmitted.isNotBlank()) throw e
            Log.w(TAG, "Primary chat model ${rc.aiPrimaryModel} timed out; failing over to ${rc.aiFallbackModel}", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (latestEmitted.isNotBlank()) throw e
            when {
                isAuthExpiredError(e) -> {
                    val refreshed = authRefresher()
                    if (!refreshed) {
                        throw AuthExpiredException(mapAuthExpiredMessage(language), e)
                    }
                    withTimeout(CHAT_PRIMARY_TIMEOUT_MS) {
                        aiClient.generateDirectStream(
                            modelName = rc.aiPrimaryModel,
                            thinkingLevel = ThinkingLevel.LOW,
                            prompt = prompt
                        ).collect { accumulated ->
                            if (accumulated.isNotEmpty()) {
                                latestEmitted = accumulated
                                emit(accumulated)
                            }
                        }
                    }
                    streamCompleted = latestEmitted.isNotBlank()
                }
                isAppCheckTokenError(e) -> {
                    val tokenStatus = appCheckVerifier(appContext, true)
                    lastObservedTokenStatus = tokenStatus
                    chatTokenStatus = tokenStatus
                    if (!tokenStatus.validJwt) {
                        throw Exception(resolveUserFacingErrorMessage(e, language, tokenStatus), e)
                    }
                    delayFn(450L)
                    withTimeout(CHAT_PRIMARY_TIMEOUT_MS) {
                        aiClient.generateDirectStream(
                            modelName = rc.aiPrimaryModel,
                            thinkingLevel = ThinkingLevel.LOW,
                            prompt = prompt
                        ).collect { accumulated ->
                            if (accumulated.isNotEmpty()) {
                                latestEmitted = accumulated
                                emit(accumulated)
                            }
                        }
                    }
                    streamCompleted = latestEmitted.isNotBlank()
                }
                isNonTransientClientError(e) -> {
                    throw Exception(resolveUserFacingErrorMessage(e, language, chatTokenStatus), e)
                }
                isTransientFailoverError(e) -> {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary chat model failed (${e.javaClass.name}); failing over to ${rc.aiFallbackModel}", e)
                    delayFn(350L)
                }
                else -> throw Exception(resolveUserFacingErrorMessage(e, language, chatTokenStatus), e)
            }
        }

        if (!streamCompleted) {
            try {
                withTimeout(CHAT_FALLBACK_TIMEOUT_MS) {
                    aiClient.generateDirectStream(
                        modelName = rc.aiFallbackModel,
                        thinkingLevel = ThinkingLevel.MINIMAL,
                        prompt = prompt
                    ).collect { accumulated ->
                        if (accumulated.isNotEmpty()) {
                            emit(accumulated)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAuthExpiredError(e)) {
                    throw AuthExpiredException(mapAuthExpiredMessage(language), e)
                }
                throw Exception(resolveUserFacingErrorMessage(e, language, chatTokenStatus), e)
            }
        }
    }

    suspend fun translateScanContent(
        scan: ScanRecord,
        agronomistNote: String,
        comparisonSummary: String?,
        observedDifferences: List<String>,
        followUpQuestion: String?,
        followUpAnswer: String?,
        targetLanguage: AppLanguage
    ): Result<TranslatedScanContent> {
        return try {
            val targetDesc = if (targetLanguage == AppLanguage.BANGLA) {
                "natural, easy-to-understand Bangla (বাংলা) used by Bangladeshi farmers and gardeners"
            } else {
                "clear, natural, concise English used by Bangladeshi farmers and gardeners"
            }
            val origCandidates = scan.parsedCandidateDiseases()
            val origProducts = scan.parsedVerifiedRecommendedProducts()
            val payloadJson = JSONObject().apply {
                put("cropDisplayName", scan.cropDisplayName)
                put("cropVariety", scan.cropVariety.orEmpty())
                put("plantOverview", scan.plantOverview.orEmpty())
                put("diseaseName", scan.diseaseName)
                put("summary", scan.summary)
                put("symptoms", JSONArray(scan.symptoms))
                put("immediateActions", JSONArray(scan.immediateActions))
                put("preventionTips", JSONArray(scan.preventionTips))
                put("nearbySummary", scan.nearbySummary.orEmpty())
                put("agronomistNote", agronomistNote)
                put("comparisonSummary", comparisonSummary.orEmpty())
                put("observedDifferences", JSONArray(observedDifferences))
                put("followUpQuestion", followUpQuestion.orEmpty())
                put("followUpAnswer", followUpAnswer.orEmpty())
                put("candidateDiseases", JSONArray().apply {
                    origCandidates.forEach { c ->
                        put(JSONObject().apply {
                            put("name", c.name)
                            put("scientificName", c.scientificName)
                            put("confidencePercent", c.confidencePercent)
                            put("distinguishingHint", c.distinguishingHint)
                        })
                    }
                })
                put("recommendedProducts", JSONArray().apply {
                    origProducts.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("title", p.title)
                            put("doseGuide", p.doseGuide)
                            put("waitingPeriod", p.waitingPeriod)
                            put("protectiveGear", p.protectiveGear)
                        })
                    }
                })
            }.toString()

            val prompt = """
                Translate the following plant diagnosis JSON accurately into $targetDesc.
                Rules:
                - Preserve agronomic accuracy (e.g., BRRI/BARI/DAE terms, dosages, crop varieties, active ingredients, allowlist IDs).
                - Preserve list item counts for symptoms, immediateActions, preventionTips, observedDifferences, candidateDiseases, and recommendedProducts.
                - If an optional input string or list is empty, return an empty string or empty array for that field.
                - Return ONLY raw valid JSON matching the schema.

                Input JSON:
                $payloadJson
            """.trimIndent()

            val rcSnapshot = remoteConfigProvider()
            val jsonText = executeStructuredWithTemplatesAndResilience(
                task = StructuredTaskType.TRANSLATION,
                templateId = rcSnapshot.aiTemplateTranslation,
                rcSnapshot = rcSnapshot,
                language = targetLanguage,
                templateInputsProvider = {
                    mapOf(
                        "targetLanguageDescription" to targetDesc,
                        "payloadJson" to payloadJson
                    )
                },
                requestContent = content { text(prompt) },
                primaryTimeoutMs = TRANSLATION_PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = TRANSLATION_FALLBACK_TIMEOUT_MS
            )
            val json = JSONObject(extractJsonObjectText(jsonText))
            val translatedCandidates = mergeTranslatedCandidates(origCandidates, json.optJSONArray("candidateDiseases"))
            val translatedProducts = mergeTranslatedProducts(origProducts, json.optJSONArray("recommendedProducts"))
            Result.success(
                TranslatedScanContent(
                    cropDisplayName = json.optString("cropDisplayName").trim().ifBlank { scan.cropDisplayName },
                    cropVariety = json.optString("cropVariety").trim().takeIf { it.isNotBlank() }
                        ?: scan.cropVariety,
                    plantOverview = json.optString("plantOverview").trim().takeIf { it.isNotBlank() }
                        ?: scan.plantOverview,
                    diseaseName = json.optString("diseaseName").trim().ifBlank { scan.diseaseName },
                    summary = json.optString("summary").trim().ifBlank { scan.summary },
                    symptoms = json.optJSONArray("symptoms").toStringList(limit = 10).ifEmpty { scan.symptoms },
                    immediateActions = json.optJSONArray("immediateActions").toStringList(limit = 10)
                        .ifEmpty { scan.immediateActions },
                    preventionTips = json.optJSONArray("preventionTips").toStringList(limit = 10)
                        .ifEmpty { scan.preventionTips },
                    nearbySummary = json.optString("nearbySummary").trim().takeIf { it.isNotBlank() }
                        ?: scan.nearbySummary,
                    agronomistNote = json.optString("agronomistNote").trim().ifBlank { agronomistNote },
                    comparisonSummary = json.optString("comparisonSummary").trim().takeIf { it.isNotBlank() }
                        ?: comparisonSummary,
                    observedDifferences = json.optJSONArray("observedDifferences").toStringList(limit = 6)
                        .ifEmpty { observedDifferences },
                    followUpQuestion = json.optString("followUpQuestion").trim().takeIf { it.isNotBlank() }
                        ?: followUpQuestion,
                    followUpAnswer = json.optString("followUpAnswer").trim().takeIf { it.isNotBlank() }
                        ?: followUpAnswer,
                    candidateDiseases = translatedCandidates,
                    recommendedProducts = translatedProducts
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Translation failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun buildCropContextDescription(cropType: CropType): String = when (cropType) {
        CropType.AUTO -> "Unselected / AI Lens mode - identify any crop, fruit, vegetable, tree, herb, or flower directly from the photo"
        CropType.RICE -> "Rice / Paddy (ধান - Boro, Aman, or Aus leaf, stem, or panicle)"
        CropType.WHEAT -> "Wheat (গম - leaf, stem, or spike)"
        CropType.POTATO -> "Potato (আলু - foliage or tuber)"
        CropType.CHILI -> "Chili / Pepper (মরিচ - green/red chili leaves, curled shoots, or pods)"
        CropType.VEGETABLES -> "Vegetables (শাকসবজি - e.g., tomato, brinjal/eggplant, bottle gourd, cucumber, bitter gourd, okra)"
        CropType.JUTE -> "Jute & Mustard (পাট ও সরিষা - jute stem/leaves or mustard foliage/pods)"
        CropType.MANGO -> "Mango & Litchi (আম ও লিচু - leaves, panicles/blossoms, or developing fruit)"
        CropType.BANANA -> "Banana & Papaya (কলা ও পেঁপে - leaf or fruit)"
        CropType.FLOWER -> "Flowers & Garden Plants (ফুল ও বাগানের গাছ - e.g., rose, hibiscus, marigold, bougainvillea, jasmine, orchid)"
        CropType.OTHER -> "Other local crop or plant (ভুট্টা/ডাল/পান বা অন্যান্য - e.g., maize, lentil, pulse, betel leaf, or local fruit)"
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val softwareSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }
        val width = softwareSource.width
        val height = softwareSource.height
        if (width <= maxDim && height <= maxDim) return softwareSource
        val ratio = minOf(maxDim.toFloat() / width.coerceAtLeast(1), maxDim.toFloat() / height.coerceAtLeast(1))
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return try {
            softwareSource.scale(targetW, targetH)
        } catch (_: OutOfMemoryError) {
            val halfW = (targetW / 2).coerceAtLeast(1)
            val halfH = (targetH / 2).coerceAtLeast(1)
            softwareSource.scale(halfW, halfH)
        }
    }

    private fun encodeBitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        return baos.toByteArray()
    }

    private fun encodeBitmapToBase64(bitmap: Bitmap): String {
        return Base64.encodeToString(encodeBitmapToJpegBytes(bitmap), Base64.NO_WRAP)
    }

    private fun JSONArray?.toStringList(limit: Int): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until minOf(length(), limit)) {
            val v = optString(i).trim()
            if (v.isNotEmpty()) list.add(v)
        }
        return list
    }

    private fun parseCandidateDiseases(array: JSONArray?): List<CandidateDisease> {
        if (array == null) return emptyList()
        val list = mutableListOf<CandidateDisease>()
        for (i in 0 until minOf(array.length(), 3)) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isEmpty()) continue
            list.add(
                CandidateDisease(
                    name = name,
                    scientificName = obj.optString("scientificName").trim(),
                    confidencePercent = obj.optInt("confidencePercent", 0).coerceIn(0, 100),
                    distinguishingHint = obj.optString("distinguishingHint").trim()
                )
            )
        }
        return list
    }

    private fun parseRecommendedProductInputs(array: JSONArray?): List<AiProductRecommendationInput> {
        if (array == null) return emptyList()
        val list = mutableListOf<AiProductRecommendationInput>()
        for (i in 0 until minOf(array.length(), 5)) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val phiDays = if (obj.has("preHarvestIntervalDays") && !obj.isNull("preHarvestIntervalDays")) {
                obj.optInt("preHarvestIntervalDays", -1).takeIf { it >= 0 }
            } else {
                null
            }
            list.add(
                AiProductRecommendationInput(
                    id = id,
                    doseNote = obj.optString("doseNote").trim(),
                    preHarvestIntervalDays = phiDays,
                    protectiveGear = obj.optString("protectiveGear").trim()
                )
            )
        }
        return list
    }

    private fun mergeTranslatedCandidates(
        originals: List<CandidateDisease>,
        translatedArray: JSONArray?
    ): List<CandidateDisease> {
        if (originals.isEmpty() || translatedArray == null) return originals
        return originals.mapIndexed { idx, orig ->
            val obj = translatedArray.optJSONObject(idx) ?: return@mapIndexed orig
            orig.copy(
                name = obj.optString("name").trim().ifBlank { orig.name },
                distinguishingHint = obj.optString("distinguishingHint").trim().ifBlank { orig.distinguishingHint }
            )
        }
    }

    private fun mergeTranslatedProducts(
        originals: List<RecommendedProduct>,
        translatedArray: JSONArray?
    ): List<RecommendedProduct> {
        if (originals.isEmpty() || translatedArray == null) return originals
        return originals.mapIndexed { idx, orig ->
            val obj = translatedArray.optJSONObject(idx) ?: return@mapIndexed orig
            orig.copy(
                title = obj.optString("title").trim().ifBlank { orig.title },
                doseGuide = obj.optString("doseGuide").trim().ifBlank { orig.doseGuide },
                waitingPeriod = obj.optString("waitingPeriod").trim().ifBlank { orig.waitingPeriod },
                protectiveGear = obj.optString("protectiveGear").trim().ifBlank { orig.protectiveGear }
            )
        }
    }

    companion object {
        internal fun extractJsonObjectText(raw: String): String {
            var cleaned = raw.trim()
            if (cleaned.startsWith("```")) {
                cleaned = cleaned.removePrefix("```json")
                    .removePrefix("```JSON")
                    .removePrefix("```")
                    .trim()
                if (cleaned.endsWith("```")) {
                    cleaned = cleaned.removeSuffix("```").trim()
                }
            }
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            if (startIdx >= 0 && endIdx > startIdx) {
                return cleaned.substring(startIdx, endIdx + 1).trim()
            }
            return cleaned
        }

        fun isAuthExpiredError(throwable: Throwable?): Boolean {
            if (throwable == null) return false
            if (isAppCheckTokenError(throwable)) return false
            return generateSequence(throwable) { it.cause }.any { cause ->
                if (cause is AuthExpiredException ||
                    cause is FirebaseAuthInvalidUserException ||
                    cause is FirebaseAuthRecentLoginRequiredException
                ) {
                    return@any true
                }
                val msg = cause.message.orEmpty().lowercase()
                AUTH_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                    msg.contains("unauthenticated") ||
                    msg.contains("unauthorized") ||
                    msg.contains("invalid id token") ||
                    msg.contains("id token has expired") ||
                    msg.contains("user-token-expired") ||
                    msg.contains("token expired") ||
                    msg.contains("requires authentication") ||
                    msg.contains("requires recent login")
            }
        }

        fun isAppCheckTokenError(throwable: Throwable?): Boolean {
            if (throwable == null) return false
            return generateSequence(throwable) { it.cause }.any { cause ->
                val msg = cause.message.orEmpty().lowercase()
                val name = cause.javaClass.simpleName.lowercase()
                msg.contains("app check") ||
                    msg.contains("appcheck") ||
                    msg.contains("firebase token") ||
                    msg.contains("attestation") ||
                    msg.contains("package name not allowed") ||
                    msg.contains("recaptcha") ||
                    (msg.contains("token") && msg.contains("invalid") && !msg.contains("id token")) ||
                    (msg.contains("403") && (msg.contains("firebase") || msg.contains("forbidden"))) ||
                    name.contains("appcheck")
            }
        }
    }
}
