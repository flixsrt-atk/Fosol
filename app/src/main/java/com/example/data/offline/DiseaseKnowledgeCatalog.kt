package com.example.data.offline

import android.content.Context
import android.util.Log
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.HealthStatus
import com.example.data.model.VisualSymptomProfile
import org.json.JSONArray
import org.json.JSONObject

object DiseaseKnowledgeCatalog {
    private const val TAG = "DiseaseKnowledgeCatalog"
    private const val ASSET_NAME = "disease_knowledge_base.json"

    @Volatile
    private var cachedEntries: List<DiseaseGuideEntry>? = null

    fun loadEntries(context: Context?): List<DiseaseGuideEntry> {
        cachedEntries?.let { return it }
        if (context == null) {
            return AgronomyGuideCatalog.entries
        }
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(ASSET_NAME)
                .bufferedReader()
                .use { it.readText() }
            parseJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed to load bundled JSON knowledge base; using fallback catalog", err)
        }.getOrNull().orEmpty()

        val result = if (parsed.isNotEmpty()) parsed else AgronomyGuideCatalog.entries
        cachedEntries = result
        return result
    }

    internal fun parseJson(jsonText: String): List<DiseaseGuideEntry> {
        if (jsonText.isBlank()) return emptyList()
        val array = JSONArray(jsonText)
        val entries = mutableListOf<DiseaseGuideEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val cropType = CropType.fromWire(obj.optString("cropType"))
            val severity = HealthStatus.fromWire(obj.optString("severity"))
            val profile = parseProfile(obj.optString("visualProfile"))
            entries.add(
                DiseaseGuideEntry(
                    id = id,
                    cropType = cropType,
                    severity = severity,
                    visualProfile = profile,
                    titleBn = obj.optString("titleBn").trim(),
                    titleEn = obj.optString("titleEn").trim(),
                    scientificName = obj.optString("scientificName").trim(),
                    cropLabelBn = obj.optString("cropLabelBn").trim(),
                    cropLabelEn = obj.optString("cropLabelEn").trim(),
                    symptomsBn = obj.optString("symptomsBn").trim(),
                    symptomsEn = obj.optString("symptomsEn").trim(),
                    controlBn = obj.optString("controlBn").trim(),
                    controlEn = obj.optString("controlEn").trim(),
                    possibleCauseBn = obj.optString("possibleCauseBn").trim(),
                    possibleCauseEn = obj.optString("possibleCauseEn").trim(),
                    preventionBn = obj.optString("preventionBn").trim(),
                    preventionEn = obj.optString("preventionEn").trim(),
                    subCropKey = obj.optString("subCropKey").trim(),
                    subCropLabelBn = obj.optString("subCropLabelBn").trim(),
                    subCropLabelEn = obj.optString("subCropLabelEn").trim(),
                    immediateActionsBn = readStringArray(obj.optJSONArray("immediateActionsBn")),
                    immediateActionsEn = readStringArray(obj.optJSONArray("immediateActionsEn")),
                    keywords = readStringArray(obj.optJSONArray("keywords")),
                    wiltingBias = obj.optDouble("wiltingBias", 0.1).toFloat().coerceIn(0f, 1f),
                    curlBias = obj.optDouble("curlBias", 0.1).toFloat().coerceIn(0f, 1f)
                )
            )
        }
        return entries
    }

    private fun parseProfile(raw: String?): VisualSymptomProfile =
        VisualSymptomProfile.entries.firstOrNull { it.name == raw } ?: VisualSymptomProfile.DARK_SPOTS

    internal fun readStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optString(i).trim()
            if (item.isNotEmpty()) list.add(item)
        }
        return list
    }

    internal fun encodeStringArray(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    internal fun decodeStringArray(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            readStringArray(JSONArray(raw))
        }.getOrElse { emptyList() }
    }

    /**
     * Selects the best 1–3 catalog entries matching the farmer's selected crop and field notes
     * for grounded prompt context.
     */
    fun findTopMatches(
        context: Context?,
        cropType: CropType,
        farmerNotes: String?,
        maxEntries: Int = 3
    ): List<DiseaseGuideEntry> {
        val allEntries = loadEntries(context)
        if (allEntries.isEmpty()) return emptyList()
        val cleanNotes = farmerNotes?.trim()?.lowercase().orEmpty()
        val tokens = cleanNotes
            .split(Regex("[\\s,.;:!?()\\[\\]/\\\\-]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()

        if (cropType == CropType.AUTO && tokens.isEmpty()) {
            return emptyList()
        }

        val candidates = if (cropType != CropType.AUTO) {
            allEntries.filter { it.cropType == cropType }.ifEmpty { allEntries }
        } else {
            allEntries
        }

        val scored = candidates.mapNotNull { entry ->
            val searchable = buildString {
                append(entry.titleEn.lowercase()).append(' ')
                append(entry.titleBn.lowercase()).append(' ')
                append(entry.scientificName.lowercase()).append(' ')
                append(entry.symptomsEn.lowercase()).append(' ')
                append(entry.symptomsBn.lowercase()).append(' ')
                append(entry.subCropLabelEn.lowercase()).append(' ')
                append(entry.subCropLabelBn.lowercase()).append(' ')
                entry.keywords.forEach { append(it.lowercase()).append(' ') }
            }
            val tokenHits = tokens.count { token -> searchable.contains(token) }
            val cropBonus = if (cropType != CropType.AUTO && entry.cropType == cropType) 3 else 0
            val totalScore = cropBonus + (tokenHits * 5)
            when {
                tokens.isNotEmpty() && tokenHits > 0 -> entry to totalScore
                tokens.isEmpty() && cropType != CropType.AUTO && entry.cropType == cropType -> entry to cropBonus
                else -> null
            }
        }.sortedByDescending { it.second }

        val limit = maxEntries.coerceIn(1, 3)
        return if (scored.isNotEmpty()) {
            scored.take(limit).map { it.first }
        } else if (cropType != CropType.AUTO) {
            candidates.take(limit)
        } else {
            emptyList()
        }
    }

    fun formatGroundingReferenceBlock(entries: List<DiseaseGuideEntry>): String {
        if (entries.isEmpty()) return "None matched pre-scan; identify strictly from photo and general BRRI/BARI/DAE principles."
        return entries.take(3).joinToString("\n") { e ->
            "- [${e.id}] ${e.titleEn} / ${e.titleBn} (${e.scientificName}, ${e.severity.wireName}): Symptoms: ${e.symptomsEn} | Cultural/IPM control: ${e.controlEn}"
        }
    }

    fun isDiseaseListedForCrop(
        context: Context?,
        cropType: CropType,
        diseaseName: String,
        scientificName: String = "",
        healthStatus: HealthStatus = HealthStatus.MILD
    ): Boolean {
        if (healthStatus == HealthStatus.HEALTHY) return true
        val entries = loadEntries(context)
        val cropEntries = entries.filter { it.cropType == cropType }
        if (cropEntries.isEmpty()) return true

        val cleanDisease = diseaseName.trim().lowercase()
        val cleanScientific = scientificName.trim().lowercase()
        if (cleanDisease.isEmpty() && cleanScientific.isEmpty()) return false

        return cropEntries.any { entry ->
            val enTitle = entry.titleEn.trim().lowercase()
            val bnTitle = entry.titleBn.trim().lowercase()
            val sci = entry.scientificName.trim().lowercase()

            val titleMatch = cleanDisease.isNotEmpty() && (
                (enTitle.isNotEmpty() && (cleanDisease == enTitle || cleanDisease.contains(enTitle) || enTitle.contains(cleanDisease))) ||
                    (bnTitle.isNotEmpty() && (cleanDisease == bnTitle || cleanDisease.contains(bnTitle) || bnTitle.contains(cleanDisease)))
                )
            val sciMatch = cleanScientific.isNotEmpty() && sci.isNotEmpty() && (
                cleanScientific == sci || cleanScientific.contains(sci) || sci.contains(cleanScientific)
                )
            val keywordMatch = cleanDisease.isNotEmpty() && entry.keywords.any { kw ->
                val cleanKw = kw.trim().lowercase()
                cleanKw.length >= 4 && cleanDisease.contains(cleanKw)
            }
            titleMatch || sciMatch || keywordMatch
        }
    }
}
