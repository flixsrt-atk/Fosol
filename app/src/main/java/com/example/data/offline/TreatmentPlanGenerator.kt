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

    private const val DAY_MS = 86_400_000L

    /**
     * Pure treatment step scheduler for a single disease catalog entry and/or approved product.
     * Respects [ApprovedProductEntry.maxApplications], [ApprovedProductEntry.reapplyIntervalDays],
     * and [ApprovedProductEntry.preHarvestDays] (PHI) relative to [expectedHarvestDateEpochMs].
     * Never performs dose math beyond what [approvedProduct.doseGuide] explicitly states.
     */
    fun generateProductScheduleSteps(
        catalogEntry: DiseaseGuideEntry?,
        approvedProduct: ApprovedProductEntry?,
        startDateEpochMs: Long,
        expectedHarvestDateEpochMs: Long? = null,
        language: AppLanguage = AppLanguage.BANGLA,
        stepIdPrefix: String = "prod",
        includeCatalogActions: Boolean = true
    ): List<TreatmentPlanStep> {
        val steps = mutableListOf<TreatmentPlanStep>()

        if (includeCatalogActions && catalogEntry != null) {
            val catalogActions = (if (language == AppLanguage.BANGLA) {
                catalogEntry.immediateActionsBn
            } else {
                catalogEntry.immediateActionsEn
            }).ifEmpty {
                listOf(if (language == AppLanguage.BANGLA) catalogEntry.controlBn else catalogEntry.controlEn)
            }.map { it.trim() }.filter { it.isNotBlank() }.take(2)

            catalogActions.forEachIndexed { idx, action ->
                steps.add(
                    TreatmentPlanStep(
                        stepId = "${stepIdPrefix}_cat_${idx + 1}",
                        dayOffset = if (idx == 0) 0 else 1,
                        isFollowUp = false,
                        isDone = false,
                        productId = "",
                        title = action.take(140)
                    )
                )
            }
        }

        if (approvedProduct != null) {
            val maxApps = (approvedProduct.maxApplications ?: 1).coerceIn(1, 5)
            val intervalDays = (approvedProduct.reapplyIntervalDays ?: 7).coerceIn(1, 30)
            val phiDays = approvedProduct.preHarvestDays?.takeIf { it >= 0 }
            val daysUntilHarvest = expectedHarvestDateEpochMs?.let { harvestMs ->
                ((harvestMs - startDateEpochMs) / DAY_MS).toInt()
            }

            val productTitle = if (language == AppLanguage.BANGLA) {
                approvedProduct.productTitleBn.ifBlank { approvedProduct.productTitleEn }
            } else {
                approvedProduct.productTitleEn.ifBlank { approvedProduct.productTitleBn }
            }
            val doseVerbatim = approvedProduct.doseGuide.trim()
            val gearSuffix = approvedProduct.protectiveGear.trim()
                .takeIf { it.isNotBlank() }
                ?.let { " ($it)" }
                .orEmpty()
            val phiNote = phiDays?.let { phi ->
                if (language == AppLanguage.BANGLA) " • PHI $phi দিন" else " • PHI ${phi}d"
            }.orEmpty()

            for (appIndex in 0 until maxApps) {
                val dayOffset = appIndex * intervalDays
                val violatesPhi = daysUntilHarvest != null &&
                    phiDays != null &&
                    (daysUntilHarvest - dayOffset) < phiDays
                if (violatesPhi) {
                    val safeDaysLeft = (daysUntilHarvest ?: 0).coerceAtLeast(0)
                    val phiStopTitle = if (language == AppLanguage.BANGLA) {
                        "স্প্রে বিরতি ($productTitle): ফসল কাটা $safeDaysLeft দিনে, PHI $phiDays দিন; কর্মকর্তার পরামর্শ নিন"
                    } else {
                        "Hold spray ($productTitle): harvest in ${safeDaysLeft}d within ${phiDays}d PHI; consult officer"
                    }
                    steps.add(
                        TreatmentPlanStep(
                            stepId = "${stepIdPrefix}_phi_hold",
                            dayOffset = dayOffset.coerceAtLeast(0),
                            isFollowUp = false,
                            isDone = false,
                            productId = approvedProduct.id,
                            title = phiStopTitle.take(140)
                        )
                    )
                    break
                }

                val dosePart = if (doseVerbatim.isNotBlank()) ": $doseVerbatim" else ""
                val countPrefix = if (maxApps > 1) {
                    if (language == AppLanguage.BANGLA) "(${appIndex + 1}/$maxApps) " else "(${appIndex + 1}/$maxApps) "
                } else {
                    ""
                }
                val title = if (language == AppLanguage.BANGLA) {
                    "$countPrefix$productTitle$dosePart$gearSuffix$phiNote"
                } else {
                    "${countPrefix}Apply $productTitle$dosePart$gearSuffix$phiNote"
                }
                steps.add(
                    TreatmentPlanStep(
                        stepId = if (maxApps == 1) stepIdPrefix else "${stepIdPrefix}_${appIndex + 1}",
                        dayOffset = dayOffset,
                        isFollowUp = false,
                        isDone = false,
                        productId = approvedProduct.id,
                        title = title.take(140)
                    )
                )
            }
        }

        return steps
    }

    fun generatePlan(
        context: Context?,
        scan: ScanRecord,
        userId: String,
        language: AppLanguage,
        followUpDays: List<Int> = DEFAULT_FOLLOW_UP_DAYS,
        nowMs: Long = System.currentTimeMillis(),
        expectedHarvestDateEpochMs: Long? = null
    ): TreatmentPlan {
        val cleanFollowUps = followUpDays
            .map { it.coerceIn(1, 30) }
            .distinct()
            .sorted()
            .ifEmpty { DEFAULT_FOLLOW_UP_DAYS }

        val guideEntry = findMatchingGuideEntry(context, scan)
        val approvedEntries = resolveApprovedEntries(context, scan, language)
        val actionSteps = mutableListOf<TreatmentPlanStep>()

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
            actionSteps.add(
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

        // 2) Approved product application schedule strictly from ApprovedProductCatalog / verified scan entries
        approvedEntries.take(2).forEachIndexed { pIdx, entry ->
            val scheduled = generateProductScheduleSteps(
                catalogEntry = guideEntry,
                approvedProduct = entry,
                startDateEpochMs = nowMs,
                expectedHarvestDateEpochMs = expectedHarvestDateEpochMs,
                language = language,
                stepIdPrefix = "prod_${pIdx + 1}",
                includeCatalogActions = false
            )
            actionSteps.addAll(scheduled)
        }

        // Guarantee at least one cultural safety step if scan actions & catalog actions were empty
        if (actionSteps.isEmpty()) {
            val fallbackTitle = if (language == AppLanguage.BANGLA) {
                "আক্রান্ত পাতা আলাদা করুন এবং সকালের রোদে খেত পর্যবেক্ষণ করুন"
            } else {
                "Isolate affected leaves and inspect field drainage in morning light"
            }
            actionSteps.add(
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

        // 3) Follow-up photo checkpoints (always preserved within the 12-step cap)
        val followUpSteps = cleanFollowUps.map { day ->
            val checkpointTitle = if (language == AppLanguage.BANGLA) {
                "দিন $day: ফলো-আপ ছবি তুলে উন্নতি যাচাই করুন"
            } else {
                "Day $day: Take follow-up photo to check recovery"
            }
            TreatmentPlanStep(
                stepId = "followup_d$day",
                dayOffset = day,
                isFollowUp = true,
                isDone = false,
                productId = "",
                title = checkpointTitle
            )
        }
        val maxActions = (12 - followUpSteps.size).coerceAtLeast(1)
        val steps = (actionSteps.take(maxActions) + followUpSteps).take(12)

        return TreatmentPlan(
            userId = userId,
            scanId = scan.id,
            farmId = scan.farmId,
            cropDisplayName = scan.cropDisplayName.ifBlank { scan.cropEnum().name },
            diseaseName = scan.diseaseName.ifBlank { "Assessment" },
            status = TreatmentPlanStatus.ACTIVE.wireName,
            steps = steps.map { it.toWireString() },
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
        val maxActions = (12 - updatedFollowUps.size).coerceAtLeast(1)
        val combined = (actionSteps.take(maxActions) + updatedFollowUps).take(12)
        return plan.copy(
            steps = combined.map { it.toWireString() },
            followUpDays = cleanDays.map { it.toLong() },
            updatedAtEpochMs = nowMs
        )
    }

    private fun resolveApprovedEntries(
        context: Context?,
        scan: ScanRecord,
        language: AppLanguage
    ): List<ApprovedProductEntry> {
        val fromScan = scan.parsedVerifiedRecommendedProducts()
        if (fromScan.isEmpty()) return emptyList()
        val catalogById = ApprovedProductCatalog.loadVerifiedProducts(context)
            .associateBy { it.id.lowercase() }
        if (catalogById.isEmpty()) {
            return fromScan
                .filter { it.isVerifiedDisplaySafe() }
                .map { rec ->
                    ApprovedProductEntry(
                        id = rec.id,
                        cropTypes = emptyList(),
                        diseaseKeywords = emptyList(),
                        productTitleBn = rec.title,
                        productTitleEn = rec.title,
                        activeIngredient = rec.activeIngredient,
                        doseGuide = rec.doseGuide,
                        waitingPeriod = rec.waitingPeriod,
                        category = rec.category,
                        verificationRequired = rec.verificationRequired,
                        preHarvestDays = rec.preHarvestDays,
                        maxApplications = rec.maxApplications,
                        reapplyIntervalDays = rec.reapplyIntervalDays,
                        protectiveGear = rec.protectiveGear,
                        source = rec.source
                    )
                }
        }
        return fromScan.mapNotNull { rec ->
            val catalogEntry = catalogById[rec.id.trim().lowercase()] ?: return@mapNotNull null
            val merged = catalogEntry.toRecommendedProduct(
                language = language,
                doseOverride = rec.doseGuide,
                preHarvestOverride = rec.preHarvestDays,
                gearOverride = rec.protectiveGear
            )
            catalogEntry.copy(
                productTitleBn = if (language == AppLanguage.BANGLA) merged.title else catalogEntry.productTitleBn,
                productTitleEn = if (language == AppLanguage.ENGLISH) merged.title else catalogEntry.productTitleEn,
                doseGuide = merged.doseGuide,
                waitingPeriod = merged.waitingPeriod,
                preHarvestDays = merged.preHarvestDays,
                protectiveGear = merged.protectiveGear
            )
        }
    }
}
