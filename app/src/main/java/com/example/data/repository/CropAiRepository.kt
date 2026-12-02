package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.firebase.currentAppCheckMode
import com.example.data.firebase.ensureValidAppCheckToken
import com.example.data.firebase.warmUpAppCheck
import com.example.data.location.NearbyContextReport
import com.example.data.model.BeforeAfterComparisonResult
import com.example.data.model.CropDiagnosisResult
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.model.TranslatedScanContent
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CropAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 28_000L
private const val CHAT_TIMEOUT_MS = 25_000L
private const val PRIMARY_COOLDOWN_MS = 120_000L

class CropAiRepository(
    private val appContext: Context? = null
) {

    @Volatile
    private var primaryCooldownUntilMs: Long = 0L

    @Volatile
    private var lastTokenStatus: AppCheckTokenStatus? = null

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
                description = "2-3 practical sentences on (1) what specific active ingredient / agro-input or organic input to ask for at local Upazila agro/pesticide dealers or Upazila Agriculture Office (DAE / Krishi Office) in the user's area, and (2) local regional management advice for that location"
            )
        )
    )

    private val structuredConfig by lazy {
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = diagnosisSchema
            temperature = 0.2f
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = structuredConfig
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = structuredConfig
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL_NAME)
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL_NAME)
    }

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

    private val comparisonConfig by lazy {
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = beforeAfterComparisonSchema
            temperature = 0.2f
        }
    }

    private val primaryComparisonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = comparisonConfig
        )
    }

    private val fallbackComparisonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = comparisonConfig
        )
    }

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
            "followUpAnswer" to Schema.string(description = "Translated follow-up Q&A answer, or empty string if blank")
        ),
        optionalProperties = listOf(
            "cropVariety",
            "plantOverview",
            "nearbySummary",
            "agronomistNote",
            "comparisonSummary",
            "observedDifferences",
            "followUpQuestion",
            "followUpAnswer"
        )
    )

    private fun translationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationSchema
        temperature = 0.1f
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = translationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val fallbackTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = translationConfig(ThinkingLevel.LOW)
        )
    }

    suspend fun diagnoseCropImage(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        language: AppLanguage,
        nearbyContext: NearbyContextReport? = null,
        locationLabelHint: String? = null,
        parentScan: ScanRecord? = null
    ): Result<CropDiagnosisResult> {
        return try {
            val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 800)
            val cropContext = when (cropType) {
                CropType.AUTO -> "Unselected / AI Lens mode — identify any crop, fruit, vegetable, tree, herb, or flower directly from the photo"
                CropType.RICE -> "Rice / Paddy (ধান - Boro, Aman, or Aus leaf, stem, or panicle)"
                CropType.WHEAT -> "Wheat (গম - leaf, stem, or spike)"
                CropType.POTATO -> "Potato (আলু - foliage or tuber)"
                CropType.CHILI -> "Chili / Pepper (মরিচ - green/red chili leaves, curled shoots, or pods)"
                CropType.VEGETABLES -> "Vegetables (শাকসবজি - e.g., tomato, brinjal/eggplant, bottle gourd, cucumber, bitter gourd, okra)"
                CropType.JUTE -> "Jute & Mustard (পাট ও সরিষা - jute stem/leaves or mustard foliage/pods)"
                CropType.MANGO -> "Mango & Litchi (আম ও লিচু - leaves, panicles/blossoms, or developing fruit)"
                CropType.BANANA -> "Banana & Papaya (কলা ও পেঁপে - leaf or fruit)"
                CropType.FLOWER -> "Flowers & Garden Plants (ফুল ও বাগানের গাছ - e.g., rose, hibiscus, marigold, bougainvillea, jasmine, orchid)"
                CropType.OTHER -> "Other local crop or plant (ভুট্টা/ডাল/পান বা অন্যান্য — e.g., maize, lentil, pulse, betel leaf, or local fruit)"
            }
            val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
            val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }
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
            val locationInstruction = buildString {
                val locLabel = (nearbyContext?.locationLabel ?: locationLabelHint)?.trim()?.takeIf { it.isNotBlank() }
                if (locLabel != null) {
                    appendLine("Nearby Location Context: The farmer is in or near \"$locLabel\" (Bangladesh).")
                } else {
                    appendLine("Nearby Location Context: Exact GPS area not provided; give general Bangladesh Upazila-level guidance.")
                }
                val agroList = nearbyContext?.nearbyAgroPlaces.orEmpty()
                if (agroList.isNotEmpty()) {
                    appendLine("Mapped nearby markets / agro / agriculture offices: ${agroList.take(3).joinToString("; ") { it.substringBefore('|') }}.")
                }
                append("Populate nearbySolutionsAdvisory with practical guidance on: (a) what specific pesticide/fungicide active ingredient or bio-control input to ask for from an approved Upazila agro dealer / BCIC dealer / local market, and (b) getting free lab verification from the local Upazila Agriculture Office (DAE / উপসহকারী কৃষি কর্মকর্তা). NEVER invent fake shop names.")
            }
            val langInstruction = if (language == AppLanguage.BANGLA) {
                "Respond strictly in natural, easy-to-understand Bangla (বাংলা) suitable for Bangladeshi farmers and gardeners (except scientificName in Latin). Keep sentences clear and practical."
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

            val prompt = """
                You are an expert Bangladeshi botanist, plant pathologist, and field agronomist aligned with BRRI (Bangladesh Rice Research Institute), BARI (Bangladesh Agricultural Research Institute), and DAE crop manuals.
                Analyze the provided photo for Bangladesh's climate and growing conditions.
                $accuracyInstruction
                $varietyInstruction
                $notesInstruction
                $followUpInstruction
                $locationInstruction
                If the photo is blurry or does not clearly show a plant/flower, give an honest cautious assessment with MILD status and lower confidencePercent, advising a clearer daylight photo.
                $langInstruction
            """.trimIndent()

            val requestContent = content {
                image(scaledBitmap)
                text(prompt)
            }

            if (appContext != null) {
                lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = false)
            }

            val response = executeStructuredWithResilience(requestContent)

            val jsonText = response.text ?: throw IllegalStateException("Empty AI response")
            val json = JSONObject(jsonText)

            val parsedCategory = CropType.fromWire(json.optString("detectedCropCategory", ""))
            val resolvedCategory = when {
                parsedCategory != CropType.AUTO -> parsedCategory
                cropType != CropType.AUTO -> cropType
                else -> CropType.OTHER
            }

            val parsedStatus = HealthStatus.fromWire(json.optString("healthStatus", "MILD"))
            val rawRecovery = if (json.has("recoveryProbability") && !json.isNull("recoveryProbability")) {
                json.optInt("recoveryProbability", -1)
            } else {
                -1
            }
            val resolvedRecovery = if (rawRecovery in 0..100) {
                rawRecovery
            } else {
                when (parsedStatus) {
                    HealthStatus.HEALTHY -> 95
                    HealthStatus.MILD -> 72
                    HealthStatus.SEVERE -> 42
                }
            }

            val result = CropDiagnosisResult(
                detectedCropCategory = resolvedCategory,
                detectedCropName = json.optString("detectedCropName", "").trim(),
                plantOverview = json.optString("plantOverview", "").trim(),
                diseaseName = json.optString("diseaseName").ifBlank {
                    if (language == AppLanguage.BANGLA) "প্রাথমিক পর্যবেক্ষণ" else "Initial Observation"
                },
                scientificName = json.optString("scientificName", ""),
                detectedVariety = json.optString("detectedVariety", "").ifBlank { cleanVariety.orEmpty() },
                healthStatus = parsedStatus,
                confidencePercent = json.optInt("confidencePercent", 75).coerceIn(0, 100),
                recoveryProbability = resolvedRecovery,
                summary = json.optString("summary", ""),
                symptoms = json.optJSONArray("symptoms").toStringList(limit = 6),
                immediateActions = json.optJSONArray("immediateActions").toStringList(limit = 6),
                preventionTips = json.optJSONArray("preventionTips").toStringList(limit = 6),
                agronomistNote = json.optString("agronomistNote", ""),
                nearbySolutionsAdvisory = json.optString("nearbySolutionsAdvisory", "").trim()
            )
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Crop diagnosis timed out on both primary and fallback models", e)
            val msg = if (language == AppLanguage.BANGLA) {
                "AI সার্ভার সাড়া দিতে সময় বেশি নিচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
            } else {
                "AI analysis timed out. Please try again."
            }
            Result.failure(Exception(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Crop diagnosis failed", e)
            val friendlyMsg = mapFriendlyErrorMessage(e, language)
            Result.failure(if (friendlyMsg != null) Exception(friendlyMsg, e) else e)
        }
    }

    suspend fun compareBeforeAfterImages(
        originalBitmap: Bitmap,
        actualAfterBitmap: Bitmap,
        scan: ScanRecord,
        language: AppLanguage
    ): Result<BeforeAfterComparisonResult> {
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

            if (appContext != null) {
                lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = false)
            }

            val response = executeStructuredWithResilience(
                requestContent = requestContent,
                primaryModel = primaryComparisonModel,
                fallbackModel = fallbackComparisonModel
            )

            val jsonText = response.text ?: throw IllegalStateException("Empty AI comparison response")
            val json = JSONObject(jsonText)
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
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Before/After comparison timed out", e)
            val msg = if (language == AppLanguage.BANGLA) {
                "তুলনামূলক বিশ্লেষণে সময় বেশি লাগছে। আবার চেষ্টা করুন।"
            } else {
                "Comparison timed out. Please try again."
            }
            Result.failure(Exception(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Before/After comparison failed", e)
            val friendly = mapFriendlyErrorMessage(e, language)
            Result.failure(if (friendly != null) Exception(friendly, e) else e)
        }
    }

    private suspend fun executeStructuredWithResilience(
        requestContent: com.google.firebase.ai.type.Content,
        primaryModel: com.google.firebase.ai.GenerativeModel = primaryStructuredModel,
        fallbackModel: com.google.firebase.ai.GenerativeModel = fallbackStructuredModel
    ): com.google.firebase.ai.type.GenerateContentResponse {
        val now = System.currentTimeMillis()
        val skipPrimary = now < primaryCooldownUntilMs

        if (!skipPrimary) {
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) {
                    primaryModel.generateContent(requestContent)
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME timed out (${PRIMARY_TIMEOUT_MS}ms); switching to $FALLBACK_MODEL_NAME", e)
                primaryCooldownUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                when {
                    isAppCheckTokenError(e) -> {
                        val preflightAlreadyFailed = lastTokenStatus?.validJwt == false
                        if (preflightAlreadyFailed) {
                            throw e
                        }
                        Log.w(TAG, "App Check token rejected on primary model; resetting/refreshing token and retrying", e)
                        lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = true)
                        if (lastTokenStatus?.validJwt == false) {
                            throw e
                        }
                        delay(450L)
                        return runFallbackWithSingleOverloadRetry(requestContent, fallbackModel)
                    }
                    isTransientModelOverloadError(e) -> {
                        Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME overloaded; cooling down and switching to $FALLBACK_MODEL_NAME", e)
                        primaryCooldownUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                        delay(350L)
                    }
                    else -> throw e
                }
            }
        } else {
            Log.d(TAG, "Primary model in cool-down; using fast $FALLBACK_MODEL_NAME directly.")
        }

        return runFallbackWithSingleOverloadRetry(requestContent, fallbackModel)
    }

    private suspend fun runFallbackWithSingleOverloadRetry(
        requestContent: com.google.firebase.ai.type.Content,
        fallbackModel: com.google.firebase.ai.GenerativeModel = fallbackStructuredModel
    ): com.google.firebase.ai.type.GenerateContentResponse {
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContent(requestContent)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when {
                isAppCheckTokenError(e) -> {
                    if (lastTokenStatus?.validJwt == false) {
                        throw e
                    }
                    Log.w(TAG, "App Check token error on fallback model; refreshing once and retrying", e)
                    lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = true)
                    if (lastTokenStatus?.validJwt == false) {
                        throw e
                    }
                    delay(450L)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackModel.generateContent(requestContent)
                    }
                }
                isTransientModelOverloadError(e) -> {
                    Log.w(TAG, "Fallback model $FALLBACK_MODEL_NAME briefly busy; retrying once after 1s", e)
                    delay(1_000L)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackModel.generateContent(requestContent)
                    }
                }
                else -> throw e
            }
        }
    }

    private fun mapFriendlyErrorMessage(e: Exception, language: AppLanguage): String? {
        return when {
            isAppCheckTokenError(e) -> {
                val status = lastTokenStatus
                val modeLabel = (status?.mode ?: currentAppCheckMode).label
                val isLocalAcquisitionFailure = status != null && !status.validJwt
                val rawReason = status?.failureReason?.trim().orEmpty()
                val lowerReason = rawReason.lowercase()
                val isAttestationOrThrottle = lowerReason.contains("app attestation failed") ||
                    lowerReason.contains("too many attempts") ||
                    lowerReason.contains("permission_denied") ||
                    lowerReason.contains("403")
                val reasonSuffix = rawReason
                    .takeIf { it.isNotBlank() && !it.startsWith("Dummy or empty") }
                    ?.take(140)
                    ?.let { "\n[$it]" }
                    .orEmpty()
                if (language == AppLanguage.BANGLA) {
                    when {
                        isLocalAcquisitionFailure && isAttestationOrThrottle ->
                            "নিরাপত্তা যাচাই সাময়িকভাবে প্রত্যাখ্যাত বা অপেক্ষমাণ ($modeLabel)। Play Store-এর বাইরে ইনস্টল করা APK-তে reCAPTCHA যাচাই আটকাতে পারে—অ্যাপটি সম্পূর্ণ বন্ধ করে আবার খুলুন বা AI Studio Preview ব্যবহার করুন।$reasonSuffix"
                        isLocalAcquisitionFailure ->
                            "নিরাপত্তা টোকেন তৈরি করা যায়নি ($modeLabel)। ফোনে VPN বা Private DNS চালু থাকলে বন্ধ করুন, Google Play Services ও ইন্টারনেট/সময় ঠিক আছে কিনা দেখে আবার চেষ্টা করুন।$reasonSuffix"
                        else ->
                            "Firebase App Check টোকেন সার্ভার থেকে যাচাই হয়নি ($modeLabel)। ফোনে VPN চালু থাকলে বন্ধ করুন, ইন্টারনেট/তারিখ ঠিক করুন অথবা অফলাইন মোডে স্ক্যান করে রাখুন।"
                    }
                } else {
                    when {
                        isLocalAcquisitionFailure && isAttestationOrThrottle ->
                            "Security attestation was rejected or is in cooldown ($modeLabel). On sideloaded APKs outside Google Play, reCAPTCHA Enterprise may reject verification—force-close & reopen the app, enable non-Play-Store distribution on the Firebase reCAPTCHA key, or use AI Studio Preview.$reasonSuffix"
                        isLocalAcquisitionFailure ->
                            "Could not obtain a valid security token ($modeLabel). Disable any VPN or Private DNS, verify internet, automatic date/time, and Google Play Services, then tap Try Again.$reasonSuffix"
                        else ->
                            "Firebase App Check rejected the token ($modeLabel). If you are using a VPN, disable it and check date/time; on sideloaded debug builds, reCAPTCHA Enterprise may also block verification outside Google Play or AI Studio Preview."
                    }
                }
            }
            isTransientModelOverloadError(e) -> if (language == AppLanguage.BANGLA) {
                "AI সার্ভারে এখন সাময়িকভাবে অতিরিক্ত চাপ রয়েছে। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
            } else {
                "The AI server is experiencing temporary high demand. Please wait a few seconds and try again."
            }
            else -> null
        }
    }

    fun isLikelyNetworkError(throwable: Throwable): Boolean {
        if (isAppCheckTokenError(throwable) || isTransientModelOverloadError(throwable)) {
            return false
        }
        return generateSequence(throwable) { it.cause }.any { cause ->
            val name = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            cause is java.io.IOException ||
                name.contains("unknownhost") ||
                msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("network error") ||
                msg.contains("no address associated") ||
                msg.contains("offline")
        }
    }

    private fun isAppCheckTokenError(throwable: Throwable): Boolean {
        return generateSequence(throwable) { it.cause }.any { cause ->
            val msg = cause.message.orEmpty().lowercase()
            val name = cause.javaClass.simpleName.lowercase()
            msg.contains("app check") ||
                msg.contains("appcheck") ||
                msg.contains("firebase token") ||
                msg.contains("attestation") ||
                (msg.contains("token") && msg.contains("invalid")) ||
                (msg.contains("403") && (msg.contains("firebase") || msg.contains("forbidden"))) ||
                name.contains("appcheck")
        }
    }

    private fun isTransientModelOverloadError(throwable: Throwable): Boolean {
        return generateSequence(throwable) { it.cause }.any { cause ->
            val name = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            msg.contains("high demand") ||
                msg.contains("overloaded") ||
                msg.contains("temporarily unavailable") ||
                msg.contains("resource exhausted") ||
                msg.contains("too many requests") ||
                msg.contains("try again later") ||
                msg.contains("deadline exceeded") ||
                msg.contains("503") ||
                msg.contains("429") ||
                msg.contains("500") ||
                name.contains("serviceunavailable") ||
                name.contains("quota")
        }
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
        val varietyLine = scan.cropVariety?.takeIf { it.isNotBlank() }?.let { "\n            - Variety/Type: $it" }.orEmpty()
        val overviewLine = scan.plantOverview?.takeIf { it.isNotBlank() }?.let { "\n            - Plant Origin/Info: $it" }.orEmpty()
        val notesLine = scan.farmerNotes?.takeIf { it.isNotBlank() }?.let { "\n            - User notes: $it" }.orEmpty()
        val prompt = """
            You are a helpful Bangladeshi botanist and field agronomist (aligned with BRRI, BARI, and Upazila DAE advisory practices) assisting a user after a plant/crop scan.
            Scan Context:
            - Plant / Crop: ${scan.cropDisplayName} (${scan.cropType})$varietyLine$overviewLine$notesLine
            - Finding: ${scan.diseaseName} (${scan.scientificName})
            - Severity: ${scan.healthStatus}
            - Summary: ${scan.summary}

            User's follow-up question: "$question"
            $langNote
            Always remind the user to consult a local Upazila agriculture officer (উপজেলা কৃষি অফিসার / উপসহকারী কৃষি কর্মকর্তা) before applying strong chemical pesticides.
        """.trimIndent()

        if (appContext != null) {
            lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = false)
        }

        val accumulated = StringBuilder()
        val skipPrimary = System.currentTimeMillis() < primaryCooldownUntilMs
        var streamCompleted = false

        if (!skipPrimary) {
            try {
                withTimeout(CHAT_TIMEOUT_MS) {
                    primaryChatModel.generateContentStream(prompt).collect { chunk ->
                        val text = chunk.text.orEmpty()
                        if (text.isNotEmpty()) {
                            accumulated.append(text)
                            emit(accumulated.toString())
                        }
                    }
                }
                streamCompleted = accumulated.isNotEmpty()
            } catch (e: TimeoutCancellationException) {
                if (accumulated.isNotEmpty()) throw e
                Log.w(TAG, "Primary chat model timed out; retrying with $FALLBACK_MODEL_NAME", e)
                primaryCooldownUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (accumulated.isNotEmpty()) throw e
                when {
                    isAppCheckTokenError(e) -> {
                        lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = true)
                        delay(450L)
                    }
                    isTransientModelOverloadError(e) -> {
                        Log.w(TAG, "Primary chat model busy; retrying with $FALLBACK_MODEL_NAME", e)
                        primaryCooldownUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                        delay(350L)
                    }
                    else -> throw Exception(mapFriendlyErrorMessage(e, language) ?: e.localizedMessage, e)
                }
            }
        }

        if (!streamCompleted) {
            try {
                withTimeout(CHAT_TIMEOUT_MS) {
                    fallbackChatModel.generateContentStream(prompt).collect { chunk ->
                        val text = chunk.text.orEmpty()
                        if (text.isNotEmpty()) {
                            accumulated.append(text)
                            emit(accumulated.toString())
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = mapFriendlyErrorMessage(e, language)
                if (friendly != null) throw Exception(friendly, e) else throw e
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
            val payloadJson = JSONObject().apply {
                put("cropDisplayName", scan.cropDisplayName)
                put("cropVariety", scan.cropVariety.orEmpty())
                put("plantOverview", scan.plantOverview.orEmpty())
                put("diseaseName", scan.diseaseName)
                put("summary", scan.summary)
                put("symptoms", org.json.JSONArray(scan.symptoms))
                put("immediateActions", org.json.JSONArray(scan.immediateActions))
                put("preventionTips", org.json.JSONArray(scan.preventionTips))
                put("nearbySummary", scan.nearbySummary.orEmpty())
                put("agronomistNote", agronomistNote)
                put("comparisonSummary", comparisonSummary.orEmpty())
                put("observedDifferences", org.json.JSONArray(observedDifferences))
                put("followUpQuestion", followUpQuestion.orEmpty())
                put("followUpAnswer", followUpAnswer.orEmpty())
            }.toString()

            val prompt = """
                Translate the following plant diagnosis JSON accurately into $targetDesc.
                Rules:
                - Preserve agronomic accuracy (e.g., BRRI/BARI/DAE terms, dosages, crop varieties, active ingredients).
                - Preserve list item counts for symptoms, immediateActions, preventionTips, and observedDifferences.
                - If an optional input string or list is empty, return an empty string or empty array for that field.
                - Return ONLY raw valid JSON matching the schema.

                Input JSON:
                $payloadJson
            """.trimIndent()

            if (appContext != null) {
                lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = false)
            }

            val jsonText = executeTranslationStreamingWithFailover(prompt)
            val json = JSONObject(jsonText)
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
                        ?: followUpAnswer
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

    private suspend fun executeTranslationStreamingWithFailover(prompt: String): String {
        val streamPrompt: suspend (com.google.firebase.ai.GenerativeModel) -> String = { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) buf.append(text)
            }
            buf.toString().also {
                if (it.isBlank()) throw IllegalStateException("Empty translation stream")
            }
        }
        try {
            return withTimeout(15_000L) {
                streamPrompt(primaryTranslationModel)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast translation timed out; falling back to $PRIMARY_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckTokenError(e)) {
                lastTokenStatus = ensureValidAppCheckToken(appContext, forceRefresh = true)
                delay(350L)
            } else if (!isTransientModelOverloadError(e)) {
                Log.w(TAG, "Fast translation error (${e.message}); trying fallback model")
            }
        }
        return withTimeout(22_000L) {
            streamPrompt(fallbackTranslationModel)
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun org.json.JSONArray?.toStringList(limit: Int): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until minOf(length(), limit)) {
            val v = optString(i).trim()
            if (v.isNotEmpty()) list.add(v)
        }
        return list
    }
}
