package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CropDiagnosisResult
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CropAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val MODEL_TIMEOUT_MS = 45_000L

class CropAiRepository {

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "diseaseName" to Schema.string(description = "Common disease name or Healthy Leaf/Pod in requested language"),
            "scientificName" to Schema.string(description = "Scientific pathogen name if diseased, or empty string if healthy"),
            "detectedVariety" to Schema.string(description = "Confirmed or auto-detected crop variety, cultivar, sub-type, or growth stage visible in photo (e.g., Boro Rice leaf, Tomato, Bogra Chili), or empty string if uncertain"),
            "healthStatus" to Schema.enumeration(
                values = listOf("HEALTHY", "MILD", "SEVERE"),
                description = "Overall triage severity"
            ),
            "confidencePercent" to Schema.integer(description = "Integer confidence between 0 and 100"),
            "summary" to Schema.string(description = "2-3 simple farmer-friendly sentences explaining what was found"),
            "symptoms" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 visual symptoms observed in the photo"
            ),
            "immediateActions" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 clear, practical immediate care steps"
            ),
            "preventionTips" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 preventive field hygiene steps"
            ),
            "agronomistNote" to Schema.string(description = "Short note on when to contact a local agriculture officer")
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

    suspend fun diagnoseCropImage(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        language: AppLanguage
    ): Result<CropDiagnosisResult> {
        return try {
            val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
            val cropContext = when (cropType) {
                CropType.RICE -> "Rice / Paddy (ধান - Boro, Aman, or Aus leaf, stem, or panicle)"
                CropType.WHEAT -> "Wheat (গম - leaf, stem, or spike)"
                CropType.POTATO -> "Potato (আলু - foliage or tuber)"
                CropType.CHILI -> "Chili / Pepper (মরিচ - green/red chili leaves, curled shoots, or pods)"
                CropType.VEGETABLES -> "Vegetables (শাকসবজি - e.g., tomato, brinjal/eggplant, bottle gourd, cucumber, bitter gourd, okra)"
                CropType.JUTE -> "Jute & Mustard (পাট ও সরিষা - jute stem/leaves or mustard foliage/pods)"
                CropType.MANGO -> "Mango & Litchi (আম ও লিচু - leaves, panicles/blossoms, or developing fruit)"
                CropType.BANANA -> "Banana & Papaya (কলা ও পেঁপে - leaf or fruit)"
                CropType.OTHER -> "Bangladeshi local field crop (e.g., maize, lentil, pulse, betel leaf, or fruit)"
            }
            val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
            val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }
            val varietyInstruction = if (cleanVariety != null) {
                "Farmer-specified crop variety / sub-type: \"$cleanVariety\". Factor this specific cultivar/type and its known disease resistance/susceptibility in Bangladesh into your advice, and confirm/refine it in detectedVariety."
            } else {
                "Crop variety / sub-type was set to Auto-detect. Inspect the photo carefully and populate detectedVariety with the likely Bangladeshi crop sub-type, variety group, or growth stage (e.g., Boro/Aman rice panicle, Tomato foliage, Chili fruit) if visually identifiable, or empty string if uncertain."
            }
            val notesInstruction = if (cleanNotes != null) {
                "Additional field context provided by the farmer: \"$cleanNotes\". Incorporate this observation into your diagnosis and immediateActions."
            } else {
                ""
            }
            val langInstruction = if (language == AppLanguage.BANGLA) {
                "Respond strictly in natural, easy-to-understand Bangla (বাংলা) suitable for Bangladeshi rural farmers (except scientificName in Latin). Keep sentences short and practical."
            } else {
                "Respond in clear, simple English suitable for Bangladeshi farmers (except scientificName in Latin)."
            }

            val prompt = """
                You are an expert Bangladeshi plant pathologist and field agronomist aligned with BRRI (Bangladesh Rice Research Institute), BARI (Bangladesh Agricultural Research Institute), and DAE (Department of Agricultural Extension) crop manuals.
                Analyze the provided crop photo for Bangladesh's climate and farming conditions. Selected crop category: $cropContext.
                $varietyInstruction
                $notesInstruction
                If the photo is blurry or does not show a plant clearly, still give an honest cautious assessment with MILD status and lower confidencePercent, advising a clearer daylight photo.
                $langInstruction
            """.trimIndent()

            val requestContent = content {
                image(scaledBitmap)
                text(prompt)
            }

            val response = try {
                withTimeout(MODEL_TIMEOUT_MS) {
                    primaryStructuredModel.generateContent(requestContent)
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME timed out; retrying with $FALLBACK_MODEL_NAME", e)
                delay(500L)
                withTimeout(MODEL_TIMEOUT_MS) {
                    fallbackStructuredModel.generateContent(requestContent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTransientModelOverloadError(e)) {
                    Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME busy; retrying with $FALLBACK_MODEL_NAME", e)
                    delay(600L)
                    withTimeout(MODEL_TIMEOUT_MS) {
                        fallbackStructuredModel.generateContent(requestContent)
                    }
                } else {
                    throw e
                }
            }

            val jsonText = response.text ?: throw IllegalStateException("Empty AI response")
            val json = JSONObject(jsonText)

            val result = CropDiagnosisResult(
                diseaseName = json.optString("diseaseName").ifBlank {
                    if (language == AppLanguage.BANGLA) "প্রাথমিক পর্যবেক্ষণ" else "Initial Observation"
                },
                scientificName = json.optString("scientificName", ""),
                detectedVariety = json.optString("detectedVariety", "").ifBlank { cleanVariety.orEmpty() },
                healthStatus = HealthStatus.fromWire(json.optString("healthStatus", "MILD")),
                confidencePercent = json.optInt("confidencePercent", 75).coerceIn(0, 100),
                summary = json.optString("summary", ""),
                symptoms = json.optJSONArray("symptoms").toStringList(limit = 6),
                immediateActions = json.optJSONArray("immediateActions").toStringList(limit = 6),
                preventionTips = json.optJSONArray("preventionTips").toStringList(limit = 6),
                agronomistNote = json.optString("agronomistNote", "")
            )
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Crop diagnosis timed out on both primary and fallback models", e)
            val msg = if (language == AppLanguage.BANGLA) {
                "পরীক্ষায় সময় বেশি লাগছে। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।"
            } else {
                "Analysis timed out. Please check your connection and try again."
            }
            Result.failure(Exception(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Crop diagnosis failed", e)
            if (isTransientModelOverloadError(e)) {
                val msg = if (language == AppLanguage.BANGLA) {
                    "AI সার্ভারে এখন সাময়িকভাবে অতিরিক্ত চাপ রয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                } else {
                    "The AI server is experiencing temporary high demand. Please try again shortly."
                }
                Result.failure(Exception(msg, e))
            } else {
                Result.failure(e)
            }
        }
    }

    fun isLikelyNetworkError(throwable: Throwable): Boolean {
        return generateSequence(throwable) { it.cause }.any { cause ->
            val name = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            cause is java.io.IOException ||
                cause is TimeoutCancellationException ||
                name.contains("network") ||
                name.contains("timeout") ||
                name.contains("unknownhost") ||
                msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("network") ||
                msg.contains("offline") ||
                msg.contains("timed out") ||
                msg.contains("timeout") ||
                (name.contains("unavailable") && !msg.contains("high demand") && !msg.contains("overloaded"))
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
                msg.contains("503") ||
                msg.contains("429") ||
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
            "উত্তর সহজ, স্পষ্ট বাংলায় (বুলেট পয়েন্টসহ) দিন যাতে কৃষক সহজে বুঝতে পারেন।"
        } else {
            "Answer in clear, concise, farmer-friendly English with short bullet points."
        }
        val varietyLine = scan.cropVariety?.takeIf { it.isNotBlank() }?.let { "\n            - Variety/Type: $it" }.orEmpty()
        val notesLine = scan.farmerNotes?.takeIf { it.isNotBlank() }?.let { "\n            - Farmer notes: $it" }.orEmpty()
        val prompt = """
            You are a helpful Bangladeshi field agronomist (aligned with BRRI, BARI, and Upazila DAE advisory practices) assisting a farmer after a crop scan.
            Scan Context:
            - Crop: ${scan.cropDisplayName} (${scan.cropType})$varietyLine$notesLine
            - Finding: ${scan.diseaseName} (${scan.scientificName})
            - Severity: ${scan.healthStatus}
            - Summary: ${scan.summary}

            Farmer's follow-up question: "$question"
            $langNote
            Always remind the farmer to consult a local Upazila agriculture officer (উপজেলা কৃষি অফিসার / উপসহকারী কৃষি কর্মকর্তা) before applying strong chemical pesticides.
        """.trimIndent()

        val accumulated = StringBuilder()
        try {
            withTimeout(MODEL_TIMEOUT_MS) {
                primaryChatModel.generateContentStream(prompt).collect { chunk ->
                    val text = chunk.text.orEmpty()
                    if (text.isNotEmpty()) {
                        accumulated.append(text)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (accumulated.isNotEmpty()) throw e
            Log.w(TAG, "Primary chat model timed out; retrying with $FALLBACK_MODEL_NAME", e)
            withTimeout(MODEL_TIMEOUT_MS) {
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
            if (accumulated.isEmpty() && isTransientModelOverloadError(e)) {
                Log.w(TAG, "Primary chat model busy; retrying with $FALLBACK_MODEL_NAME", e)
                withTimeout(MODEL_TIMEOUT_MS) {
                    fallbackChatModel.generateContentStream(prompt).collect { chunk ->
                        val text = chunk.text.orEmpty()
                        if (text.isNotEmpty()) {
                            accumulated.append(text)
                            emit(accumulated.toString())
                        }
                    }
                }
            } else {
                throw e
            }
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
