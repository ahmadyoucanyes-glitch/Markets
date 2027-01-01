package com.example.domain

import com.example.data.demo.DemoMarketsStore
import com.example.domain.engine.AccountingRules
import com.example.domain.engine.ReferenceScenario
import com.example.domain.model.CashRoundingStep
import com.example.domain.model.CostMicroIqd
import com.example.domain.model.DomainError
import com.example.domain.model.DomainResult
import com.example.domain.model.ExchangeRate
import com.example.domain.model.IqdAmount
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PurchaseLine
import com.example.domain.model.ReturnLine
import com.example.domain.model.SaleLine
import com.example.domain.model.SalePaymentBreakdown
import com.example.domain.model.UsdAmount
import com.example.domain.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests validating Markets OS accounting rules, money precision,
 * role/idempotency invariants, edge cases, and the full Section 6 reference workday scenario.
 */
class MarketsOsAccountingTest {

    @Test
    fun `money precision and iraqi denomination rounding work without floating point`() {
        val rate = ExchangeRate(1_500L)
        assertEquals(IqdAmount(30_000L), rate.usdToIqd(UsdAmount.fromDollars(20L)))
        assertEquals(UsdAmount.fromDollars(10L), rate.iqdToUsd(IqdAmount(15_000L)))

        assertEquals(IqdAmount(1_250L), IqdAmount(1_200L).roundToDenomination(CashRoundingStep.IQD_250))
        assertEquals(IqdAmount(1_500L), IqdAmount(1_380L).roundToDenomination(CashRoundingStep.IQD_250))
        assertEquals(IqdAmount(1_000L), IqdAmount(1_120L).roundToDenomination(CashRoundingStep.IQD_250))
        assertEquals(IqdAmount(1_500L), IqdAmount(1_250L).roundToDenomination(CashRoundingStep.IQD_500))

        assertEquals("1,500 د.ع", IqdAmount(1_500L).formatArabic())
        assertEquals("$20", UsdAmount.fromDollars(20L).formatUsd())
        assertEquals("$20.50", UsdAmount(2_050L).formatUsd())
    }

    @Test
    fun `moving weighted average handles exact fractional and zero stock cases`() {
        // Section 6 exact case: 46 @ 2000 + 46 @ 2200 = 193,200 / 92 = 2,100
        val exact = AccountingRules.calculateMovingWeightedAverage(
            existingQty = 46L,
            existingAvgCost = CostMicroIqd.fromWholeIqd(2_000L),
            incomingQty = 46L,
            incomingUnitCost = IqdAmount(2_200L),
        )
        assertEquals(CostMicroIqd.fromWholeIqd(2_100L), exact)

        // Fractional case: 1 @ 2000 + 2 @ 2200 = 6400 / 3 = 2133.3333 IQD
        val fractional = AccountingRules.calculateMovingWeightedAverage(
            existingQty = 1L,
            existingAvgCost = CostMicroIqd.fromWholeIqd(2_000L),
            incomingQty = 2L,
            incomingUnitCost = IqdAmount(2_200L),
        )
        assertEquals(21_333_333L, fractional.micros)
        assertEquals(IqdAmount(6_400L), fractional.totalCostForQuantity(3L))

        // Zero stock resets average cost directly to incoming unit cost
        val fromZero = AccountingRules.calculateMovingWeightedAverage(
            existingQty = 0L,
            existingAvgCost = CostMicroIqd.fromWholeIqd(9_999L),
            incomingQty = 10L,
            incomingUnitCost = IqdAmount(1_750L),
        )
        assertEquals(CostMicroIqd.fromWholeIqd(1_750L), fromZero)
    }

    @Test
    fun `section 6 full workday scenario matches every reference result after shortage approval`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val result = ReferenceScenario.execute(
            storeRepo = store,
            inventoryRepo = store,
            salesRepo = store,
            customersRepo = store,
            returnsRepo = store,
            purchasesRepo = store,
            cashboxRepo = store,
            shiftsRepo = store,
            approveShortageAsLoss = true,
        )
        assertTrue(result is DomainResult.Success)
        val report = (result as DomainResult.Success).value
        assertTrue("Expected all checks to pass, failed: ${report.checks.filterNot { it.matched }}", report.allPassed)

        val snap = store.snapshot.value
        assertEquals(IqdAmount(67_000L), snap.netSalesIqd)
        assertEquals(IqdAmount(44_000L), snap.netCashSalesIqd)
        assertEquals(IqdAmount(14_000L), snap.creditSalesIqd)
        assertEquals(IqdAmount(9_000L), snap.electronicSalesIqd)
        assertEquals(IqdAmount(52_600L), snap.netCogsIqd)
        assertEquals(IqdAmount(14_400L), snap.grossProfitIqd)
        assertEquals(IqdAmount(10_000L), snap.operatingExpensesIqd)
        assertEquals(IqdAmount(25_000L), snap.ownerWithdrawalsIqd)
        assertEquals(IqdAmount(4_400L), snap.operatingProfitIqd)
        assertEquals(IqdAmount(1_000L), snap.approvedShortageLossIqd)
        assertEquals(IqdAmount(3_400L), snap.netResultAfterShortageIqd)
        assertEquals(IqdAmount(53_000L), snap.cashboxIqd)
        assertEquals(UsdAmount.fromDollars(10L), snap.cashboxUsd)
        assertEquals(IqdAmount(9_000L), snap.electronicCollectionIqd)
        assertEquals(IqdAmount(248_600L), snap.totalInventoryValueIqd)
        assertTrue(snap.balanceSheetBalanced)
        assertEquals(IqdAmount(369_600L), snap.totalAssetsInIqd)
    }

    @Test
    fun `section 6 before shortage approval preserves expected 54000 box and 4400 result`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val result = ReferenceScenario.execute(
            storeRepo = store,
            inventoryRepo = store,
            salesRepo = store,
            customersRepo = store,
            returnsRepo = store,
            purchasesRepo = store,
            cashboxRepo = store,
            shiftsRepo = store,
            approveShortageAsLoss = false,
        )
        assertTrue(result is DomainResult.Success)
        val report = (result as DomainResult.Success).value
        assertTrue("Expected all pre-approval checks to pass: ${report.checks.filterNot { it.matched }}", report.allPassed)

        val snap = store.snapshot.value
        assertEquals(IqdAmount(54_000L), snap.cashboxIqd)
        assertEquals(IqdAmount(4_400L), snap.netResultAfterShortageIqd)
        assertEquals(IqdAmount.ZERO, snap.approvedShortageLossIqd)
        assertTrue(snap.balanceSheetBalanced)
        assertEquals(IqdAmount(370_600L), snap.totalAssetsInIqd)
    }

    @Test
    fun `idempotency key prevents duplicate sale recording`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val juice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_JUICE_ID }

        val first = store.recordSale(
            idempotencyKey = "dup-key-1",
            lines = listOf(SaleLine(juice.id, juice.name, 2L, juice.salePriceIqd, juice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(3_000L)),
            customerId = null,
            note = "first",
            allowNegativeStockOverride = false,
        )
        val second = store.recordSale(
            idempotencyKey = "dup-key-1",
            lines = listOf(SaleLine(juice.id, juice.name, 2L, juice.salePriceIqd, juice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(3_000L)),
            customerId = null,
            note = "duplicate retry",
            allowNegativeStockOverride = false,
        )
        assertTrue(first is DomainResult.Success)
        assertTrue(second is DomainResult.Error && second.error is DomainError.DuplicateOperation)
        assertEquals(1, store.getSales().size)
        assertEquals(38L, store.getProducts().first { it.id == juice.id }.quantityOnHand)
    }

    @Test
    fun `cashier role cannot execute owner withdrawal negative override or shortage approval`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        store.switchRole(UserRole.CASHIER)
        val oil = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_OIL_ID }

        val draw = store.recordOwnerWithdrawal("w-1", IqdAmount(5_000L), "unauthorized")
        assertTrue(draw is DomainResult.Error && draw.error is DomainError.PermissionDenied)

        val negativeSale = store.recordSale(
            idempotencyKey = "neg-1",
            lines = listOf(SaleLine(oil.id, oil.name, 999L, oil.salePriceIqd, oil.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(999L * 3_500L)),
            customerId = null,
            note = "override attempt",
            allowNegativeStockOverride = true,
        )
        assertTrue(negativeSale is DomainResult.Error && negativeSale.error is DomainError.PermissionDenied)

        val blockedNormal = store.recordSale(
            idempotencyKey = "neg-2",
            lines = listOf(SaleLine(oil.id, oil.name, 21L, oil.salePriceIqd, oil.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(21L * 3_500L)),
            customerId = null,
            note = "over available",
            allowNegativeStockOverride = false,
        )
        assertTrue(blockedNormal is DomainResult.Error && blockedNormal.error is DomainError.InsufficientStock)
        assertFalse(store.snapshot.value.currentUser.role.canViewProfitReports)
    }

    @Test
    fun `return after purchase cost change restores original sale cost snapshot`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val rice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_RICE_ID }

        // Sell 10 rice when cost = 2,000
        val saleRes = store.recordSale(
            idempotencyKey = "ret-cost-1",
            lines = listOf(SaleLine(rice.id, rice.name, 10L, IqdAmount(2_500L), rice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(25_000L)),
            customerId = null,
            note = "before cost change",
            allowNegativeStockOverride = false,
        ) as DomainResult.Success

        // Buy 40 rice @ 2,500 -> remaining 40 @ 2,000 + 40 @ 2,500 => avg = 2,250
        store.recordPurchase(
            idempotencyKey = "ret-cost-2",
            supplierId = ReferenceScenario.SUPPLIER_MAIN_ID,
            lines = listOf(PurchaseLine(rice.id, rice.name, 40L, IqdAmount(2_500L))),
            paidCashIqd = IqdAmount.ZERO,
            note = "cost increase",
        )
        assertEquals(
            CostMicroIqd.fromWholeIqd(2_250L),
            store.getProducts().first { it.id == rice.id }.averageCostMicros,
        )

        // Return 2 rice from original invoice: COGS reversed MUST be 2 * 2,000 = 4,000 (NOT 4,500!)
        val retRes = store.recordReturn(
            idempotencyKey = "ret-cost-3",
            originalInvoiceId = saleRes.value.id,
            lines = listOf(
                ReturnLine(rice.id, rice.name, 2L, IqdAmount(2_500L), CostMicroIqd.fromWholeIqd(2_500L), isResellable = true),
            ),
            refundCashIqd = IqdAmount(5_000L),
            refundCreditAdjustmentIqd = IqdAmount.ZERO,
            reason = "return after cost change",
        ) as DomainResult.Success
        assertEquals(IqdAmount(4_000L), retRes.value.totalCogsReversalIqd)
        assertTrue(store.snapshot.value.balanceSheetBalanced)

        // Over-returning remaining qty must fail
        val overReturn = store.recordReturn(
            idempotencyKey = "ret-cost-4",
            originalInvoiceId = saleRes.value.id,
            lines = listOf(
                ReturnLine(rice.id, rice.name, 9L, IqdAmount(2_500L), CostMicroIqd.fromWholeIqd(2_000L)),
            ),
            refundCashIqd = IqdAmount(22_500L),
            refundCreditAdjustmentIqd = IqdAmount.ZERO,
            reason = "too many",
        )
        assertTrue(overReturn is DomainResult.Error && overReturn.error is DomainError.InvalidReturn)
    }

    @Test
    fun `debt collection and fx exchange do not inflate sales or profit`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val openingSales = store.snapshot.value.netSalesIqd
        val openingProfit = store.snapshot.value.grossProfitIqd

        store.collectDebt("col-1", ReferenceScenario.CUSTOMER_ABU_MOHAMMED_ID, IqdAmount(20_000L), "collection")
        assertEquals(openingSales, store.snapshot.value.netSalesIqd)
        assertEquals(openingProfit, store.snapshot.value.grossProfitIqd)
        assertEquals(IqdAmount(120_000L), store.snapshot.value.cashboxIqd)

        // Sell something for $10 so USD box has funds, then exchange $10
        val juice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_JUICE_ID }
        store.recordSale(
            idempotencyKey = "fx-sale",
            lines = listOf(SaleLine(juice.id, juice.name, 10L, IqdAmount(1_500L), juice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.MIXED, usdReceived = UsdAmount.fromDollars(10L)),
            customerId = null,
            note = "usd sale",
            allowNegativeStockOverride = false,
        )
        val salesAfterSale = store.snapshot.value.netSalesIqd
        val profitAfterSale = store.snapshot.value.grossProfitIqd

        store.exchangeUsdToIqd("fx-1", UsdAmount.fromDollars(10L), ExchangeRate(1_500L), "exchange")
        assertEquals(salesAfterSale, store.snapshot.value.netSalesIqd)
        assertEquals(profitAfterSale, store.snapshot.value.grossProfitIqd)
        assertTrue(store.snapshot.value.balanceSheetBalanced)
    }
}
