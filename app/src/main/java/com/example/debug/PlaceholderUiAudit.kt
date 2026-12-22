package com.example.debug

import android.content.Context
import com.example.BuildConfig
import com.example.data.legal.LegalDocType
import com.example.data.legal.LegalDocumentCatalog
import com.example.data.location.FallbackDaeOfficeCatalog
import com.example.data.location.UpazilaAgriOfficeCatalog
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.weather.WeatherRiskScorer
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor

/**
 * Debug-build guardrail that scans all user-facing strings in [UiStrings] and all bundled JSON
 * records surfaced in the UI for placeholder markers ("TODO", "PLACEHOLDER", "dae_todo").
 */
object PlaceholderUiAudit {
    val FORBIDDEN_TOKENS: List<String> = listOf("TODO", "PLACEHOLDER", "dae_todo")
    val LEGAL_INSERT_TOKENS: List<String> = listOf("INSERT_")

    fun findForbiddenToken(
        text: String,
        tokens: List<String> = FORBIDDEN_TOKENS
    ): String? {
        if (text.isBlank()) return null
        val lower = text.lowercase()
        return tokens.firstOrNull { token -> lower.contains(token.lowercase()) }
    }

    fun auditTexts(
        labeledTexts: Map<String, String>,
        tokens: List<String> = FORBIDDEN_TOKENS
    ): List<String> {
        val violations = mutableListOf<String>()
        labeledTexts.forEach { (label, value) ->
            val matched = findForbiddenToken(value, tokens)
            if (matched != null) {
                violations += "$label matched '$matched': ${value.take(120)}"
            }
        }
        return violations
    }

    fun collectUiStringsMap(
        strings: UiStrings,
        prefix: String
    ): Map<String, String> {
        val map = linkedMapOf<String, String>()
        UiStrings::class.java.declaredMethods
            .sortedBy { it.name }
            .forEach { method ->
                if (method.parameterCount == 0 && method.returnType == String::class.java) {
                    val value = runCatching { method.invoke(strings) as? String }.getOrNull()
                    if (!value.isNullOrBlank()) {
                        map["$prefix.${method.name}"] = value
                    }
                }
            }
        return map
    }

    fun collectBundledUiTexts(context: Context): Map<String, String> {
        val map = linkedMapOf<String, String>()

        ApprovedProductCatalog.loadVerifiedProducts(context).forEachIndexed { idx, entry ->
            val prefix = "approved_products[$idx:${entry.id}]"
            map["$prefix.id"] = entry.id
            map["$prefix.productTitleBn"] = entry.productTitleBn
            map["$prefix.productTitleEn"] = entry.productTitleEn
            map["$prefix.activeIngredient"] = entry.activeIngredient
            map["$prefix.doseGuide"] = entry.doseGuide
            map["$prefix.waitingPeriod"] = entry.waitingPeriod
            map["$prefix.category"] = entry.category
            map["$prefix.protectiveGear"] = entry.protectiveGear
            map["$prefix.source"] = entry.source
        }

        FallbackDaeOfficeCatalog.loadEntries(context).forEachIndexed { idx, office ->
            val prefix = "fallback_dae_offices[$idx:${office.id}]"
            map["$prefix.id"] = office.id
            map["$prefix.divisionBn"] = office.divisionBn
            map["$prefix.divisionEn"] = office.divisionEn
            map["$prefix.nameBn"] = office.nameBn
            map["$prefix.nameEn"] = office.nameEn
            map["$prefix.addressBn"] = office.addressBn
            map["$prefix.addressEn"] = office.addressEn
            office.phone?.let { map["$prefix.phone"] = it }
        }

        UpazilaAgriOfficeCatalog.loadEntries(context).forEachIndexed { idx, office ->
            val prefix = "upazila_agri_offices[$idx:${office.name}]"
            map["$prefix.name"] = office.name
            map["$prefix.upazila"] = office.upazila
            map["$prefix.district"] = office.district
            office.phone?.let { map["$prefix.phone"] = it }
            map["$prefix.source"] = office.source
        }

        WeatherRiskScorer.loadRules(context).forEachIndexed { idx, rule ->
            val prefix = "weather_risk_rules[$idx:${rule.id}]"
            map["$prefix.id"] = rule.id
            map["$prefix.noteBn"] = rule.noteBn
            map["$prefix.noteEn"] = rule.noteEn
        }

        DiseaseKnowledgeCatalog.loadEntries(context).forEachIndexed { idx, guide ->
            val prefix = "disease_knowledge_base[$idx:${guide.id}]"
            map["$prefix.id"] = guide.id
            map["$prefix.titleBn"] = guide.titleBn
            map["$prefix.titleEn"] = guide.titleEn
            map["$prefix.scientificName"] = guide.scientificName
            map["$prefix.cropLabelBn"] = guide.cropLabelBn
            map["$prefix.cropLabelEn"] = guide.cropLabelEn
            map["$prefix.symptomsBn"] = guide.symptomsBn
            map["$prefix.symptomsEn"] = guide.symptomsEn
            map["$prefix.controlBn"] = guide.controlBn
            map["$prefix.controlEn"] = guide.controlEn
            map["$prefix.possibleCauseBn"] = guide.possibleCauseBn
            map["$prefix.possibleCauseEn"] = guide.possibleCauseEn
            map["$prefix.preventionBn"] = guide.preventionBn
            map["$prefix.preventionEn"] = guide.preventionEn
            map["$prefix.subCropLabelBn"] = guide.subCropLabelBn
            map["$prefix.subCropLabelEn"] = guide.subCropLabelEn
            guide.immediateActionsBn.forEachIndexed { aIdx, action ->
                map["$prefix.immediateActionsBn[$aIdx]"] = action
            }
            guide.immediateActionsEn.forEachIndexed { aIdx, action ->
                map["$prefix.immediateActionsEn[$aIdx]"] = action
            }
        }

        return map
    }

    fun collectLegalDocumentTexts(context: Context): Map<String, String> {
        val map = linkedMapOf<String, String>()
        listOf(LegalDocType.PRIVACY_POLICY, LegalDocType.TERMS_OF_USE).forEach { docType ->
            val doc = LegalDocumentCatalog.loadDocument(context, docType) ?: return@forEach
            val prefix = docType.assetFileName
            map["$prefix.version"] = doc.version
            map["$prefix.effectiveDate"] = doc.effectiveDate
            map["$prefix.legalEntity"] = doc.legalEntity
            map["$prefix.contactEmail"] = doc.contactEmail
            doc.governingLaw?.let { map["$prefix.governingLaw"] = it }
            map["$prefix.titleBn"] = doc.titleBn
            map["$prefix.titleEn"] = doc.titleEn
            doc.sections.forEachIndexed { idx, section ->
                val secPrefix = "$prefix.sections[$idx:${section.id}]"
                map["$secPrefix.headingBn"] = section.headingBn
                map["$secPrefix.bodyBn"] = section.bodyBn
                map["$secPrefix.headingEn"] = section.headingEn
                map["$secPrefix.bodyEn"] = section.bodyEn
            }
        }
        return map
    }

    fun auditLegalPlaceholders(context: Context): List<String> =
        auditTexts(
            labeledTexts = collectLegalDocumentTexts(context),
            tokens = FORBIDDEN_TOKENS + LEGAL_INSERT_TOKENS
        )

    fun runFullAudit(
        context: Context,
        includeLegalInsertTokens: Boolean = true
    ): List<String> {
        val allTexts = linkedMapOf<String, String>()
        allTexts.putAll(collectUiStringsMap(stringsFor(AppLanguage.BANGLA), "UiStrings.bn"))
        allTexts.putAll(collectUiStringsMap(stringsFor(AppLanguage.ENGLISH), "UiStrings.en"))
        allTexts.putAll(collectBundledUiTexts(context))
        val legalTexts = collectLegalDocumentTexts(context)
        val violations = auditTexts(allTexts, FORBIDDEN_TOKENS).toMutableList()
        val legalTokens = if (includeLegalInsertTokens) {
            FORBIDDEN_TOKENS + LEGAL_INSERT_TOKENS
        } else {
            FORBIDDEN_TOKENS
        }
        violations.addAll(auditTexts(legalTexts, legalTokens))
        return violations
    }

    fun assertNoPlaceholdersInDebug(
        context: Context,
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        includeLegalInsertTokens: Boolean = true
    ) {
        if (!isDebugBuild) return
        val violations = runFullAudit(context, includeLegalInsertTokens = includeLegalInsertTokens)
        if (violations.isNotEmpty()) {
            throw IllegalStateException(
                "Debug placeholder audit detected ${violations.size} placeholder string(s):\n" +
                    violations.joinToString("\n")
            )
        }
    }
}
