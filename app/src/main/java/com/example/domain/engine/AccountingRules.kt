package com.example.domain.engine

import com.example.domain.model.CostMicroIqd
import com.example.domain.model.IqdAmount
import com.example.domain.model.RoundingMode
import com.example.domain.model.divideRounded

/**
 * Pure deterministic accounting rules for Markets OS.
 *
 * Every function here is side-effect free and unit-tested independently from Android and storage.
 */
object AccountingRules {

    /**
     * Moving Weighted Average Cost (المتوسط المرجح المتحرك):
     *   newAvgMicros = (existingQty * existingAvgMicros + incomingQty * incomingCostMicros)
     *                  / (existingQty + incomingQty)
     *
     * Edge-case policy (Phase 1 architectural freeze):
     * - If existingQty <= 0 (zero or override negative stock), the incoming purchase cost becomes
     *   the new unit average cost cleanly to avoid division anomalies.
     * - Uses scaled 4-decimal [CostMicroIqd] (1 IQD = 10,000 micros) with HALF_UP rounding.
     */
    fun calculateMovingWeightedAverage(
        existingQty: Long,
        existingAvgCost: CostMicroIqd,
        incomingQty: Long,
        incomingUnitCost: IqdAmount,
        roundingMode: RoundingMode = RoundingMode.HALF_UP,
    ): CostMicroIqd {
        require(incomingQty > 0L) { "Incoming purchase quantity must be positive" }
        require(incomingUnitCost.value >= 0L) { "Incoming purchase unit cost cannot be negative" }

        val incomingMicros = CostMicroIqd.fromWholeIqd(incomingUnitCost)
        if (existingQty <= 0L) {
            return incomingMicros
        }

        val currentValMicros = Math.multiplyExact(existingQty, existingAvgCost.micros)
        val addedValMicros = Math.multiplyExact(incomingQty, incomingMicros.micros)
        val totalValMicros = Math.addExact(currentValMicros, addedValMicros)
        val totalQty = Math.addExact(existingQty, incomingQty)

        return CostMicroIqd(divideRounded(totalValMicros, totalQty, roundingMode))
    }

    /**
     * Policy for returning a resellable item into inventory:
     * Restores the unit at the original sale's cost snapshot so COGS reversal matches historical sale cost,
     * and recalculates Moving Weighted Average across the updated stock quantity.
     */
    fun calculateAverageCostAfterResellableReturn(
        currentQty: Long,
        currentAvgCost: CostMicroIqd,
        returnedQty: Long,
        originalSaleUnitCost: CostMicroIqd,
        roundingMode: RoundingMode = RoundingMode.HALF_UP,
    ): CostMicroIqd {
        require(returnedQty > 0L) { "Returned quantity must be positive" }
        if (currentQty <= 0L) return originalSaleUnitCost

        val currentVal = Math.multiplyExact(currentQty, currentAvgCost.micros)
        val returnVal = Math.multiplyExact(returnedQty, originalSaleUnitCost.micros)
        val totalVal = Math.addExact(currentVal, returnVal)
        val totalQty = Math.addExact(currentQty, returnedQty)
        return CostMicroIqd(divideRounded(totalVal, totalQty, roundingMode))
    }
}
