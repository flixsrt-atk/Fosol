package com.example.data.offline

import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import kotlin.math.ceil

enum class RecoveryTrend {
    BASELINE,
    IMPROVING,
    SAME,
    WORSE
}

data class RecoveryTimelineNode(
    val scan: ScanRecord,
    val trendVsPrevious: RecoveryTrend,
    val deltaRecoveryPct: Int?
)

data class PreHarvestConflict(
    val farmName: String,
    val maxPreHarvestDays: Int,
    val daysUntilHarvest: Int
)

object RecoveryTimelineAnalyzer {

    fun buildTimelineChain(
        anchorScan: ScanRecord,
        allScans: List<ScanRecord>
    ): List<RecoveryTimelineNode> {
        val byId = allScans.associateBy { it.id }
        val byParent = allScans
            .filter { !it.parentScanId.isNullOrBlank() }
            .groupBy { it.parentScanId!! }

        // Walk upward to root ancestor (cycle-safe)
        val visitedUp = mutableSetOf<String>()
        var root = anchorScan
        while (!root.parentScanId.isNullOrBlank() && visitedUp.add(root.id)) {
            val parent = byId[root.parentScanId!!] ?: break
            root = parent
        }

        // Traverse forward along follow-up children chronologically
        val chain = mutableListOf<ScanRecord>()
        val visitedDown = mutableSetOf<String>()
        fun walk(current: ScanRecord) {
            if (!visitedDown.add(current.id)) return
            chain.add(current)
            val directChildren = byParent[current.id].orEmpty()
                .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            if (directChildren.isNotEmpty()) {
                directChildren.forEach { walk(it) }
            } else if (!current.lastFollowUpScanId.isNullOrBlank()) {
                byId[current.lastFollowUpScanId!!]?.let { walk(it) }
            }
        }
        walk(root)

        return chain.mapIndexed { idx, scan ->
            if (idx == 0) {
                RecoveryTimelineNode(
                    scan = scan,
                    trendVsPrevious = RecoveryTrend.BASELINE,
                    deltaRecoveryPct = null
                )
            } else {
                val prev = chain[idx - 1]
                val currPct = scan.recoveryProbability?.toInt()
                val prevPct = prev.recoveryProbability?.toInt()
                val delta = if (currPct != null && prevPct != null) currPct - prevPct else null
                val trend = classifyTrend(prev, scan, delta)
                RecoveryTimelineNode(
                    scan = scan,
                    trendVsPrevious = trend,
                    deltaRecoveryPct = delta
                )
            }
        }
    }

    fun classifyTrend(
        previous: ScanRecord,
        current: ScanRecord,
        deltaRecoveryPct: Int?
    ): RecoveryTrend {
        if (deltaRecoveryPct != null) {
            if (deltaRecoveryPct >= 5) return RecoveryTrend.IMPROVING
            if (deltaRecoveryPct <= -5) return RecoveryTrend.WORSE
        }
        val prevSeverity = severityRank(previous.statusEnum())
        val currSeverity = severityRank(current.statusEnum())
        return when {
            currSeverity < prevSeverity -> RecoveryTrend.IMPROVING
            currSeverity > prevSeverity -> RecoveryTrend.WORSE
            else -> RecoveryTrend.SAME
        }
    }

    fun mapTrendToPlanStatus(trend: RecoveryTrend): TreatmentPlanStatus = when (trend) {
        RecoveryTrend.IMPROVING -> TreatmentPlanStatus.IMPROVING
        RecoveryTrend.WORSE -> TreatmentPlanStatus.WORSE
        RecoveryTrend.SAME, RecoveryTrend.BASELINE -> TreatmentPlanStatus.SAME
    }

    private fun severityRank(status: HealthStatus): Int = when (status) {
        HealthStatus.HEALTHY -> 0
        HealthStatus.MILD -> 1
        HealthStatus.SEVERE -> 2
    }

    fun findPreHarvestConflict(
        farm: FarmRecord,
        activePlans: List<TreatmentPlan>,
        allScans: List<ScanRecord>,
        productsCatalog: List<ApprovedProductEntry>,
        nowMs: Long = System.currentTimeMillis()
    ): PreHarvestConflict? {
        val harvestMs = farm.expectedHarvestDateEpochMs ?: return null
        val diffMs = harvestMs - nowMs
        if (diffMs < 0L) return null
        val daysUntilHarvest = ceil(diffMs / 86_400_000.0).toInt().coerceAtLeast(0)

        val scanById = allScans.associateBy { it.id }
        val catalogPhiById = productsCatalog.associate { it.id.lowercase() to it.preHarvestDays }
        val farmPlans = activePlans.filter { plan ->
            plan.farmId == farm.id && plan.statusEnum() != TreatmentPlanStatus.COMPLETED
        }
        if (farmPlans.isEmpty()) return null

        var maxPhi = 0
        farmPlans.forEach { plan ->
            plan.parsedSteps().forEach { step ->
                if (step.productId.isNotBlank()) {
                    val phi = catalogPhiById[step.productId.lowercase()] ?: 0
                    if (phi > maxPhi) maxPhi = phi
                }
            }
            val linkedScan = scanById[plan.scanId]
            linkedScan?.parsedRecommendedProducts()?.forEach { prod ->
                val phi = prod.preHarvestDays ?: catalogPhiById[prod.id.lowercase()] ?: 0
                if (phi > maxPhi) maxPhi = phi
            }
        }

        if (maxPhi > 0 && maxPhi > daysUntilHarvest) {
            return PreHarvestConflict(
                farmName = farm.name,
                maxPreHarvestDays = maxPhi,
                daysUntilHarvest = daysUntilHarvest
            )
        }
        return null
    }
}
