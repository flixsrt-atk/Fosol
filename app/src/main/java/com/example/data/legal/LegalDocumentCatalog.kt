package com.example.data.legal

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.i18n.AppLanguage
import org.json.JSONObject

enum class LegalDocType(
    val assetFileName: String,
    val defaultWebUrl: String
) {
    PRIVACY_POLICY(
        assetFileName = "legal_privacy.json",
        defaultWebUrl = BuildConfig.PRIVACY_POLICY_URL
    ),
    TERMS_OF_USE(
        assetFileName = "legal_terms.json",
        defaultWebUrl = BuildConfig.TERMS_OF_USE_URL
    )
}

data class LegalSection(
    val id: String,
    val headingBn: String,
    val bodyBn: String,
    val headingEn: String,
    val bodyEn: String
) {
    fun heading(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) headingBn.ifBlank { headingEn } else headingEn.ifBlank { headingBn }

    fun body(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) bodyBn.ifBlank { bodyEn } else bodyEn.ifBlank { bodyBn }
}

data class LegalDocument(
    val docId: String,
    val version: String,
    val effectiveDate: String,
    val legalEntity: String,
    val contactEmail: String,
    val governingLaw: String?,
    val titleBn: String,
    val titleEn: String,
    val sections: List<LegalSection>
) {
    fun title(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) titleBn.ifBlank { titleEn } else titleEn.ifBlank { titleBn }
}

object LegalDocumentCatalog {
    private const val TAG = "LegalDocumentCatalog"

    @Volatile
    private var cachedPrivacy: LegalDocument? = null

    @Volatile
    private var cachedTerms: LegalDocument? = null

    fun loadDocument(context: Context, docType: LegalDocType): LegalDocument? {
        when (docType) {
            LegalDocType.PRIVACY_POLICY -> cachedPrivacy?.let { return it }
            LegalDocType.TERMS_OF_USE -> cachedTerms?.let { return it }
        }
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(docType.assetFileName)
                .bufferedReader()
                .use { it.readText() }
            parseJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed loading ${docType.assetFileName}", err)
        }.getOrNull()

        if (parsed != null) {
            when (docType) {
                LegalDocType.PRIVACY_POLICY -> cachedPrivacy = parsed
                LegalDocType.TERMS_OF_USE -> cachedTerms = parsed
            }
        }
        return parsed
    }

    internal fun parseJson(jsonText: String): LegalDocument? {
        if (jsonText.isBlank()) return null
        val obj = JSONObject(jsonText)
        val sectionsArr = obj.optJSONArray("sections") ?: return null
        val sections = mutableListOf<LegalSection>()
        for (i in 0 until sectionsArr.length()) {
            val sec = sectionsArr.optJSONObject(i) ?: continue
            val headingBn = sec.optString("headingBn").trim()
            val bodyBn = sec.optString("bodyBn").trim()
            val headingEn = sec.optString("headingEn").trim()
            val bodyEn = sec.optString("bodyEn").trim()
            if (headingBn.isEmpty() && headingEn.isEmpty()) continue
            sections += LegalSection(
                id = sec.optString("id", "sec_$i").trim(),
                headingBn = headingBn,
                bodyBn = bodyBn,
                headingEn = headingEn,
                bodyEn = bodyEn
            )
        }
        return LegalDocument(
            docId = obj.optString("docId").trim(),
            version = obj.optString("version", "1.0").trim(),
            effectiveDate = obj.optString("effectiveDate").trim(),
            legalEntity = obj.optString("legalEntity").trim(),
            contactEmail = obj.optString("contactEmail").trim(),
            governingLaw = obj.optString("governingLaw").trim().takeIf { it.isNotBlank() },
            titleBn = obj.optString("titleBn").trim(),
            titleEn = obj.optString("titleEn").trim(),
            sections = sections
        )
    }
}
