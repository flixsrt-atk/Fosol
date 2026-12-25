package com.example.data.offline

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import com.example.i18n.AppLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

enum class OfflinePlantDecision {
    DEFINITE_PLANT,
    DEFINITE_NOT_PLANT,
    UNCERTAIN
}

data class OfflineLabelScore(
    val text: String,
    val confidence: Float
)

data class OfflinePlantDetectionOutcome(
    val decision: OfflinePlantDecision,
    val confidencePercent: Int,
    val detectedObject: String = "",
    val usedMlKit: Boolean = false
)

/**
 * 100% offline on-device plant verifier backed by bundled ML Kit Image Labeling
 * with pure-Kotlin ImageQualityAnalyzer fallback.
 * Works identically for both camera captures and gallery uploads without internet.
 */
object OfflinePlantDetector {

    private const val TAG = "OfflinePlantDetector"
    private const val MAX_INPUT_DIM = 512
    private const val ML_MIN_CONFIDENCE = 0.42f
    private const val DEFINITE_PLANT_CONF = 0.50f
    private const val DEFINITE_NON_PLANT_CONF = 0.55f

    private val labeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(ML_MIN_CONFIDENCE)
                .build()
        )
    }

    suspend fun detect(
        bitmap: Bitmap,
        language: AppLanguage,
        qualityConfig: ImageQualityConfig = ImageQualityConfig()
    ): OfflinePlantDetectionOutcome = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return@withContext OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.UNCERTAIN,
                confidencePercent = 0
            )
        }

        val quality = runCatching {
            ImageQualityAnalyzer.analyzeBitmap(bitmap, qualityConfig)
        }.getOrNull()

        val mlOutcome = tryClassifyWithMlKit(bitmap, language, quality)
        if (mlOutcome != null) {
            return@withContext mlOutcome
        }

        // Pure-Kotlin fallback (used if ML Kit native library is unavailable on device/JVM)
        val isNotPlant = quality != null && ImageQualityHint.NOT_A_PLANT in quality.hints
        if (isNotPlant) {
            OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.DEFINITE_NOT_PLANT,
                confidencePercent = 78,
                detectedObject = "",
                usedMlKit = false
            )
        } else {
            OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.UNCERTAIN,
                confidencePercent = 55,
                detectedObject = "",
                usedMlKit = false
            )
        }
    }

    private suspend fun tryClassifyWithMlKit(
        source: Bitmap,
        language: AppLanguage,
        quality: QualityResult?
    ): OfflinePlantDetectionOutcome? {
        var scaled: Bitmap? = null
        var softwareCopy: Bitmap? = null
        return try {
            val baseBitmap = if (source.config != Bitmap.Config.ARGB_8888) {
                source.copy(Bitmap.Config.ARGB_8888, false)?.also { softwareCopy = it } ?: source
            } else {
                source
            }
            val longEdge = max(baseBitmap.width, baseBitmap.height)
            val targetBitmap = if (longEdge > MAX_INPUT_DIM) {
                val ratio = MAX_INPUT_DIM.toFloat() / longEdge.toFloat()
                val outW = (baseBitmap.width * ratio).roundToInt().coerceAtLeast(1)
                val outH = (baseBitmap.height * ratio).roundToInt().coerceAtLeast(1)
                baseBitmap.scale(outW, outH).also { scaled = it }
            } else {
                baseBitmap
            }

            val inputImage = InputImage.fromBitmap(targetBitmap, 0)
            val labels: List<ImageLabel> = labeler.process(inputImage).await()
            val mapped = labels.map { OfflineLabelScore(it.text, it.confidence) }
            val hsvNoPlant = quality != null && ImageQualityHint.NOT_A_PLANT in quality.hints
            classifyLabels(
                labels = mapped,
                language = language,
                hsvIndicatesNoPlant = hsvNoPlant
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.d(TAG, "On-device ML Kit labeler unavailable (${t.javaClass.simpleName}): ${t.message}")
            null
        } finally {
            if (scaled != null && scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (softwareCopy != null && softwareCopy !== source && softwareCopy !== scaled && !softwareCopy.isRecycled) {
                softwareCopy.recycle()
            }
        }
    }

    /**
     * Pure-Kotlin decision engine over ML Kit image labels so unit tests can verify
     * plant/produce acceptance and non-plant rejection deterministically.
     */
    internal fun classifyLabels(
        labels: List<OfflineLabelScore>,
        language: AppLanguage,
        hsvIndicatesNoPlant: Boolean
    ): OfflinePlantDetectionOutcome {
        val sorted = labels.sortedByDescending { it.confidence }

        val bestPlant = sorted.firstOrNull { label ->
            val lower = label.text.trim().lowercase()
            PLANT_KEYWORDS.any { kw -> matchesKeyword(lower, kw) }
        }
        if (bestPlant != null && bestPlant.confidence >= DEFINITE_PLANT_CONF) {
            return OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.DEFINITE_PLANT,
                confidencePercent = (bestPlant.confidence * 100f).roundToInt().coerceIn(50, 99),
                detectedObject = localizeLabel(bestPlant.text, language),
                usedMlKit = true
            )
        }

        // Reject confident non-plant objects (excluding hands/arms because farmers hold leaves)
        val bestNonPlant = sorted.firstOrNull { label ->
            val lower = label.text.trim().lowercase()
            NON_PLANT_KEYWORDS.any { kw -> matchesKeyword(lower, kw) } &&
                HAND_EXCLUSIONS.none { ex -> lower.contains(ex) }
        }
        if (bestNonPlant != null && bestNonPlant.confidence >= DEFINITE_NON_PLANT_CONF) {
            return OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.DEFINITE_NOT_PLANT,
                confidencePercent = (bestNonPlant.confidence * 100f).roundToInt().coerceIn(55, 99),
                detectedObject = localizeLabel(bestNonPlant.text, language),
                usedMlKit = true
            )
        }

        // If ML Kit found any weaker plant hint, treat as uncertain so online check / user can proceed
        if (bestPlant != null) {
            return OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.UNCERTAIN,
                confidencePercent = (bestPlant.confidence * 100f).roundToInt().coerceIn(1, 99),
                detectedObject = localizeLabel(bestPlant.text, language),
                usedMlKit = true
            )
        }

        // If HSV confirms almost no foliage/plant tones AND ML Kit didn't detect any plant, reject
        if (hsvIndicatesNoPlant) {
            val topOther = sorted.firstOrNull { label ->
                val lower = label.text.trim().lowercase()
                HAND_EXCLUSIONS.none { ex -> lower.contains(ex) } &&
                    lower !in GENERIC_PHOTO_LABELS
            }
            return OfflinePlantDetectionOutcome(
                decision = OfflinePlantDecision.DEFINITE_NOT_PLANT,
                confidencePercent = topOther?.let { (it.confidence * 100f).roundToInt().coerceIn(60, 95) } ?: 78,
                detectedObject = topOther?.let { localizeLabel(it.text, language) }.orEmpty(),
                usedMlKit = true
            )
        }

        return OfflinePlantDetectionOutcome(
            decision = OfflinePlantDecision.UNCERTAIN,
            confidencePercent = sorted.firstOrNull()?.let { (it.confidence * 100f).roundToInt() } ?: 40,
            usedMlKit = true
        )
    }

    private fun matchesKeyword(labelLower: String, keyword: String): Boolean {
        if (labelLower == keyword) return true
        if (keyword.contains(' ')) return labelLower.contains(keyword)
        return Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(labelLower)
    }

    internal fun localizeLabel(raw: String, language: AppLanguage): String {
        val clean = raw.trim()
        if (clean.isEmpty() || language != AppLanguage.BANGLA) return clean
        val lower = clean.lowercase()
        return BANGLA_LABEL_MAP.entries.firstOrNull { (key, _) ->
            matchesKeyword(lower, key)
        }?.value ?: clean
    }

    private val PLANT_KEYWORDS = setOf(
        "plant", "houseplant", "potted plant", "terrestrial plant", "vascular plant",
        "flower", "flowerpot", "flowering plant", "petal", "blossom", "bouquet", "flora",
        "rose", "lotus", "sunflower", "tulip", "daisy", "orchid", "lily", "jasmine", "hibiscus", "marigold",
        "leaf", "leaves", "foliage", "frond", "tree", "palm", "bonsai", "shrub", "bush", "hedge",
        "fern", "moss", "grass", "lawn", "meadow", "field", "farm", "agriculture", "crop", "paddy",
        "rice", "wheat", "corn", "maize", "grain", "seed", "seedling", "sapling", "sprout", "bud",
        "branch", "twig", "stem", "bark", "trunk", "vine", "ivy", "herb", "weed", "cactus", "succulent",
        "bamboo", "forest", "jungle", "garden", "botany", "vegetation", "woodland", "canopy",
        "produce", "fruit", "vegetable", "natural foods", "whole food", "organic",
        "tomato", "potato", "chili", "pepper", "eggplant", "onion", "garlic", "carrot", "cabbage",
        "cucumber", "pumpkin", "squash", "banana", "mango", "apple", "orange", "lemon", "lime",
        "grape", "berry", "melon", "coconut", "papaya", "guava", "bean", "pea", "radish", "ginger",
        "turmeric", "mushroom", "fungus", "root", "tuber", "gourd", "herbaceous"
    )

    private val NON_PLANT_KEYWORDS = setOf(
        "person", "people", "selfie", "face", "portrait", "smile", "grin", "beard", "hair", "head",
        "moustache", "eyeglasses", "sunglasses", "eyewear", "hat", "cap",
        "clothing", "clothes", "apparel", "shirt", "t-shirt", "jersey", "dress", "jacket", "coat",
        "pants", "jeans", "shorts", "fabric", "textile", "footwear", "shoe", "sneaker", "boot", "sandal",
        "bag", "backpack", "handbag", "wallet", "watch", "jewelry",
        "car", "vehicle", "automobile", "sedan", "suv", "truck", "bus", "van", "motorcycle", "bicycle",
        "wheel", "tire", "road", "traffic", "boat", "airplane", "train",
        "building", "house", "architecture", "wall", "brick", "concrete", "room", "interior", "ceiling",
        "floor", "tile", "window", "door", "roof", "bridge", "tower", "street", "city",
        "furniture", "chair", "table", "desk", "sofa", "couch", "bed", "shelf", "cabinet", "pillow",
        "curtain", "lamp", "clock", "vase",
        "phone", "smartphone", "mobile phone", "laptop", "computer", "monitor", "screen", "television",
        "tv", "keyboard", "mouse", "electronics", "gadget", "camera", "headphones", "cable", "charger",
        "screenshot", "text", "font", "document", "paper", "book", "notebook", "magazine", "poster",
        "receipt", "newspaper", "page", "logo", "illustration", "cartoon", "drawing", "icon",
        "animal", "dog", "puppy", "cat", "kitten", "cow", "cattle", "goat", "sheep", "horse",
        "bird", "chicken", "duck", "fish", "pet", "livestock",
        "meal", "dish", "cuisine", "fast food", "sandwich", "pizza", "burger", "curry", "soup",
        "noodle", "pasta", "cake", "bread", "dessert", "cookie", "plate", "bowl", "cup", "mug",
        "glass", "bottle", "cutlery", "spoon", "fork", "tableware", "kitchenware", "drink", "coffee", "tea",
        "toy", "doll", "plastic", "metal", "tool", "box", "cardboard", "money", "currency", "sky", "cloud"
    )

    private val HAND_EXCLUSIONS = setOf("hand", "finger", "thumb", "nail", "wrist", "arm", "skin", "flesh")

    private val GENERIC_PHOTO_LABELS = setOf(
        "photography", "macro photography", "close-up", "still life", "snapshot", "image", "photo",
        "pattern", "texture", "light", "shadow", "darkness", "monochrome", "black", "white", "color"
    )

    private val BANGLA_LABEL_MAP = linkedMapOf(
        "selfie" to "সেলফি",
        "portrait" to "মানুষের ছবি",
        "face" to "মুখমণ্ডল",
        "person" to "মানুষ",
        "people" to "মানুষ",
        "smile" to "মানুষের মুখ",
        "car" to "গাড়ি",
        "vehicle" to "যানবাহন",
        "motorcycle" to "মোটরসাইকেল",
        "bicycle" to "সাইকেল",
        "bus" to "বাস",
        "truck" to "ট্রাক",
        "chair" to "চেয়ার",
        "table" to "টেবিল",
        "desk" to "ডেস্ক",
        "sofa" to "সোফা",
        "bed" to "বিছানা",
        "furniture" to "আসবাবপত্র",
        "clothing" to "কাপড়",
        "shirt" to "শার্ট",
        "dress" to "পোশাক",
        "textile" to "কাপড়",
        "fabric" to "কাপড়",
        "shoe" to "জুতা",
        "footwear" to "জুতা",
        "bag" to "ব্যাগ",
        "dog" to "কুকুর",
        "cat" to "বিড়াল",
        "cow" to "গরু",
        "goat" to "ছাগল",
        "bird" to "পাখি",
        "animal" to "প্রাণী",
        "screenshot" to "স্ক্রিনশট",
        "document" to "কাগজপত্র",
        "paper" to "কাগজ",
        "book" to "বই",
        "text" to "লেখা",
        "phone" to "মোবাইল ফোন",
        "laptop" to "ল্যাপটপ",
        "computer" to "কম্পিউটার",
        "screen" to "স্ক্রিন",
        "television" to "টিভি",
        "electronics" to "ইলেকট্রনিক ডিভাইস",
        "building" to "ভবন",
        "room" to "ঘর",
        "wall" to "দেয়াল",
        "floor" to "মেঝে",
        "window" to "জানালা",
        "door" to "দরজা",
        "meal" to "খাবার",
        "dish" to "রান্না করা খাবার",
        "fast food" to "খাবার",
        "plate" to "থালা",
        "cup" to "কাপ",
        "bottle" to "বোতল",
        "toy" to "খেলনা",
        "box" to "বাক্স",
        "sky" to "আকাশ"
    )
}
