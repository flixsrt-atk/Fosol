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
}
