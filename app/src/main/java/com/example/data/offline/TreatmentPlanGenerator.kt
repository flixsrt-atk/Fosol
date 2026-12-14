package com.example.data.offline

import android.content.Context
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.model.TreatmentPlanStep
import com.example.i18n.AppLanguage

object TreatmentPlanGenerator {
    val DEFAULT_FOLLOW_UP_DAYS: List<Int> = listOf(3, 7)

    fun findMatchingGuideEntry(
        context: Context?,
        scan: ScanRecord
    ): DiseaseGuideEntry? {
        val entries = DiseaseKnowledgeCatalog.loadEntries(context)
        if (entries.isEmpty()) return null
        val crop = scan.cropEnum()
        val diseaseLower = scan.diseaseName.trim().lowercase()
        val sciLower = scan.scientificName.trim().lowercase()

        val cropFiltered = if (crop != CropType.AUTO) {
            entries.filter { it.cropType == crop }.ifEmpty { entries }
        } else {
            entries
        }

        return cropFiltered.firstOrNull { entry ->
            (sciLower.isNotBlank() && entry.scientificName.isNotBlank() &&
                entry.scientificName.lowercase() in sciLower || sciLower in entry.scientificName.lowercase()) ||
                (diseaseLower.isNotBlank() && (
                    entry.titleBn.lowercase() in diseaseLower ||
                        diseaseLower in entry.titleBn.lowercase() ||
                        entry.titleEn.lowercase() in diseaseLower ||
                        diseaseLower in entry.titleEn.lowercase()
                    ))
        } ?: cropFiltered.firstOrNull { entry ->
            entry.keywords.any { kw -> kw.isNotBlank() && diseaseLower.contains(kw.lowercase()) }
        }
    }

    fun generatePlan(
        context: Context?,
        scan: ScanRecord,
        userId: String,
        language: AppLanguage,
        followUpDays: List<Int> = DEFAULT_FOLLOW_UP_DAYS,
        nowMs: Long = System.currentTimeMillis()
    ): TreatmentPlan {
        val cleanFollowUps = followUpDays
            .map { it.coerceIn(1, 30) }
            .distinct()
            .sorted()
            .ifEmpty { DEFAULT_FOLLOW_UP_DAYS }

        val guideEntry = findMatchingGuideEntry(context, scan)
        val approvedProducts = resolveApprovedProducts(context, scan, language)
        val steps = mutableListOf<TreatmentPlanStep>()

        // 1) Immediate safe cultural/field steps grounded in scan or catalog
        val groundedActions = scan.immediateActions
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty {
                guideEntry?.let { entry ->
                    val list = if (language == AppLanguage.BANGLA) {
                        entry.immediateActionsBn
                    } else {
                        entry.immediateActionsEn
                    }
                    list.ifEmpty {
                        listOf(
                            if (language == AppLanguage.BANGLA) entry.controlBn else entry.controlEn
                        )
                    }
                }.orEmpty()
            }
            .take(3)

        groundedActions.forEachIndexed { idx, action ->
            val dayOffset = if (idx == 0) 0 else 1
            steps.add(
                TreatmentPlanStep(
                    stepId = "act_${idx + 1}",
                    dayOffset = dayOffset,
                    isFollowUp = false,
                    isDone = false,
                    productId = "",
                    title = action.take(140)
                )
            )
        }

        // 2) Approved product application steps strictly from ApprovedProductCatalog / verified scan entries
        approvedProducts.take(2).forEachIndexed { pIdx, product ->
            val gearSuffix = product.protectiveGear.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val phiNote = product.preHarvestDays?.let { phi ->
                if (language == AppLanguage.BANGLA) " • PHI $phi দিন" else " • PHI ${phi}d"
            }.orEmpty()
            val title = if (language == AppLanguage.BANGLA) {
                "${product.title}: ${product.doseGuide}$gearSuffix$phiNote"
            } else {
                "Apply ${product.title}: ${product.doseGuide}$gearSuffix$phiNote"
            }
            steps.add(
                TreatmentPlanStep(
                    stepId = "prod_${pIdx + 1}",
                    dayOffset = if (pIdx == 0) 0 else (product.reapplyIntervalDays ?: 5),
                    isFollowUp = false,
                    isDone = false,
                    productId = product.id,
                    title = title.take(140)
                )
            )
        }

        // Guarantee at least one cultural safety step if scan actions & catalog actions were empty
        if (steps.isEmpty()) {
            val fallbackTitle = if (language == AppLanguage.BANGLA) {
                "আক্রান্ত পাতা আলাদা করুন এবং সকালের রোদে খেত পর্যবেক্ষণ করুন"
            } else {
                "Isolate affected leaves and inspect field drainage in morning light"
            }
            steps.add(
                TreatmentPlanStep(
                    stepId = "act_1",
                    dayOffset = 0,
                    isFollowUp = false,
                    isDone = false,
                    productId = "",
                    title = fallbackTitle
                )
            )
        }

        // 3) Follow-up photo checkpoints
        cleanFollowUps.forEach { day ->
            val checkpointTitle = if (language == AppLanguage.BANGLA) {
                "দিন $day: ফলো-আপ ছবি তুলে উন্নতি যাচাই করুন"
            } else {
                "Day $day: Take follow-up photo to check recovery"
            }
            steps.add(
                TreatmentPlanStep(
                    stepId = "followup_d$day",
                    dayOffset = day,
                    isFollowUp = true,
                    isDone = false,
                    productId = "",
                    title = checkpointTitle
                )
            )
        }

        return TreatmentPlan(
            userId = userId,
            scanId = scan.id,
            farmId = scan.farmId,
            cropDisplayName = scan.cropDisplayName.ifBlank { scan.cropEnum().name },
            diseaseName = scan.diseaseName.ifBlank { "Assessment" },
            status = TreatmentPlanStatus.ACTIVE.wireName,
            steps = steps.take(12).map { it.toWireString() },
            followUpDays = cleanFollowUps.map { it.toLong() },
            consecutiveWorseCount = 0L,
            latestRecoveryPercent = scan.recoveryProbability,
            startedAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
    }

    fun rebuildWithUpdatedFollowUpDays(
        plan: TreatmentPlan,
        newDays: List<Int>,
        language: AppLanguage,
        nowMs: Long = System.currentTimeMillis()
    ): TreatmentPlan {
        val cleanDays = newDays
            .map { it.coerceIn(1, 30) }
            .distinct()
            .sorted()
            .ifEmpty { DEFAULT_FOLLOW_UP_DAYS }

        val existingSteps = plan.parsedSteps()
        val actionSteps = existingSteps.filter { !it.isFollowUp }
        val existingFollowUpsByDay = existingSteps.filter { it.isFollowUp }.associateBy { it.dayOffset }

        val updatedFollowUps = cleanDays.map { day ->
            val existing = existingFollowUpsByDay[day]
            existing ?: TreatmentPlanStep(
                stepId = "followup_d$day",
                dayOffset = day,
                isFollowUp = true,
                isDone = false,
                productId = "",
                title = if (language == AppLanguage.BANGLA) {
                    "দিন $day: ফলো-আপ ছবি তুলে উন্নতি যাচাই করুন"
                } else {
                    "Day $day: Take follow-up photo to check recovery"
                }
            )
        }
        val combined = (actionSteps + updatedFollowUps).take(12)
        return plan.copy(
            steps = combined.map { it.toWireString() },
            followUpDays = cleanDays.map { it.toLong() },
            updatedAtEpochMs = nowMs
        )
    }

    private fun resolveApprovedProducts(
        context: Context?,
        scan: ScanRecord,
        language: AppLanguage
    ): List<RecommendedProduct> {
        val fromScan = scan.parsedRecommendedProducts()
        if (fromScan.isEmpty()) return emptyList()
        val catalogById = ApprovedProductCatalog.loadProducts(context).associateBy { it.id.lowercase() }
        if (catalogById.isEmpty()) {
            return fromScan.filter { !it.id.equals("custom", ignoreCase = true) }
        }
        return fromScan.mapNotNull { rec ->
            val catalogEntry = catalogById[rec.id.trim().lowercase()] ?: return@mapNotNull null
            catalogEntry.toRecommendedProduct(
                language = language,
                doseOverride = rec.doseGuide,
                preHarvestOverride = rec.preHarvestDays,
                gearOverride = rec.protectiveGear
            )
        }
    }
}
