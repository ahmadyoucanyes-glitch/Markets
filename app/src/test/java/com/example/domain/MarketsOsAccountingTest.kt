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

    @Test
    fun `local file snapshot persists full workday scenario across restart and clears on reset`() {
        val tempDir = java.nio.file.Files.createTempDirectory("markets-os-snap-test").toFile()
        try {
            val storage = com.example.data.storage.LocalFileSnapshotStorage(tempDir)
            val store1 = DemoMarketsStore(clock = { 1_700_000_000_000L }, snapshotStorage = storage)
            val exec = ReferenceScenario.execute(
                storeRepo = store1,
                inventoryRepo = store1,
                salesRepo = store1,
                customersRepo = store1,
                returnsRepo = store1,
                purchasesRepo = store1,
                cashboxRepo = store1,
                shiftsRepo = store1,
                approveShortageAsLoss = true,
            )
            assertTrue(exec is DomainResult.Success && exec.value.allPassed)
            val expectedSnapshot = store1.snapshot.value

            // Simulate full app restart with a brand-new DemoMarketsStore reading from disk
            val store2 = DemoMarketsStore(clock = { 1_700_000_005_000L }, snapshotStorage = storage)
            assertFalse(store2.recoveredFromCorruptedSnapshot)
            val reloaded = store2.snapshot.value
            assertEquals(expectedSnapshot.netSalesIqd, reloaded.netSalesIqd)
            assertEquals(expectedSnapshot.cashboxIqd, reloaded.cashboxIqd)
            assertEquals(expectedSnapshot.cashboxUsd, reloaded.cashboxUsd)
            assertEquals(expectedSnapshot.electronicCollectionIqd, reloaded.electronicCollectionIqd)
            assertEquals(expectedSnapshot.totalInventoryValueIqd, reloaded.totalInventoryValueIqd)
            assertEquals(expectedSnapshot.sales.size, reloaded.sales.size)
            assertEquals(expectedSnapshot.purchases.size, reloaded.purchases.size)
            assertEquals(expectedSnapshot.returns.size, reloaded.returns.size)
            assertEquals(expectedSnapshot.processedIdempotencyKeys, reloaded.processedIdempotencyKeys)
            assertTrue(reloaded.scenarioExecuted)
            assertTrue(reloaded.balanceSheetBalanced)

            // Reset demo data must clear disk snapshot so restart yields clean opening balances
            store2.resetDemoData()
            val store3 = DemoMarketsStore(clock = { 1_700_000_010_000L }, snapshotStorage = storage)
            assertEquals(IqdAmount(100_000L), store3.snapshot.value.cashboxIqd)
            assertEquals(UsdAmount.ZERO, store3.snapshot.value.cashboxUsd)
            assertEquals(0, store3.snapshot.value.sales.size)
            assertFalse(store3.snapshot.value.scenarioExecuted)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `corrupted or incompatible snapshot recovers safely to clean opening balances`() {
        val tempDir = java.nio.file.Files.createTempDirectory("markets-os-corrupt-test").toFile()
        try {
            val storage = com.example.data.storage.LocalFileSnapshotStorage(tempDir)
            // Case 1: malformed JSON
            storage.saveJson(DemoMarketsStore.SNAPSHOT_STORAGE_KEY, "{not-valid-json!!!")
            val recovered1 = DemoMarketsStore(clock = { 1_700_000_000_000L }, snapshotStorage = storage)
            assertTrue(recovered1.recoveredFromCorruptedSnapshot)
            assertTrue(!recovered1.recoveryWarningMessage.value.isNullOrBlank())
            assertEquals(IqdAmount(100_000L), recovered1.snapshot.value.cashboxIqd)
            assertEquals(IqdAmount(200_000L), recovered1.snapshot.value.totalInventoryValueIqd)
            assertTrue(recovered1.snapshot.value.balanceSheetBalanced)
            recovered1.dismissRecoveryWarning()
            assertEquals(null, recovered1.recoveryWarningMessage.value)

            // Case 2: incompatible schemaVersion
            storage.saveJson(
                DemoMarketsStore.SNAPSHOT_STORAGE_KEY,
                """{"schemaVersion":999,"storeName":"future","exchangeRateIqdPerUsd":1500}""",
            )
            val recovered2 = DemoMarketsStore(clock = { 1_700_000_000_000L }, snapshotStorage = storage)
            assertTrue(recovered2.recoveredFromCorruptedSnapshot)
            assertTrue(!recovered2.recoveryWarningMessage.value.isNullOrBlank())
            assertEquals(IqdAmount(100_000L), recovered2.snapshot.value.cashboxIqd)
            assertEquals(null, DemoMarketsStore(clock = { 1_700_000_000_000L }, snapshotStorage = storage).recoveryWarningMessage.value)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `invalid purchase quantities and negative unit costs return DomainError with zero mutation`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val rice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_RICE_ID }
        val before = store.snapshot.value

        val zeroQty = store.recordPurchase(
            idempotencyKey = "pur-zero",
            supplierId = ReferenceScenario.SUPPLIER_MAIN_ID,
            lines = listOf(PurchaseLine(rice.id, rice.name, 0L, IqdAmount(2_000L))),
            paidCashIqd = IqdAmount.ZERO,
            note = "zero qty",
        )
        assertTrue(zeroQty is DomainResult.Error && zeroQty.error is DomainError.ValidationFailed)
        assertEquals(before, store.snapshot.value)

        val negQty = store.recordPurchase(
            idempotencyKey = "pur-neg-qty",
            supplierId = ReferenceScenario.SUPPLIER_MAIN_ID,
            lines = listOf(PurchaseLine(rice.id, rice.name, -5L, IqdAmount(2_000L))),
            paidCashIqd = IqdAmount.ZERO,
            note = "negative qty",
        )
        assertTrue(negQty is DomainResult.Error && negQty.error is DomainError.ValidationFailed)
        assertEquals(before, store.snapshot.value)

        val negCost = store.recordPurchase(
            idempotencyKey = "pur-neg-cost",
            supplierId = ReferenceScenario.SUPPLIER_MAIN_ID,
            lines = listOf(PurchaseLine(rice.id, rice.name, 5L, IqdAmount(-100L))),
            paidCashIqd = IqdAmount.ZERO,
            note = "negative cost",
        )
        assertTrue(negCost is DomainResult.Error && negCost.error is DomainError.ValidationFailed)
        assertEquals(before, store.snapshot.value)
    }

    @Test
    fun `supplier overpayment is rejected without mutating cashbox or payable balance`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        // Increase cashbox first via cash sale so cashbox check won't mask the payable cap check
        val juice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_JUICE_ID }
        store.recordSale(
            idempotencyKey = "sale-for-cash",
            lines = listOf(SaleLine(juice.id, juice.name, 10L, IqdAmount(1_500L), juice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(15_000L)),
            customerId = null,
            note = "top up cashbox",
            allowNegativeStockOverride = false,
        )
        val before = store.snapshot.value

        val overPay = store.paySupplier(
            idempotencyKey = "spay-over",
            supplierId = ReferenceScenario.SUPPLIER_MAIN_ID,
            amountIqd = IqdAmount(100_001L),
            note = "exceeds payable",
        )
        assertTrue(overPay is DomainResult.Error && overPay.error is DomainError.ValidationFailed)
        assertEquals(before, store.snapshot.value)
    }

    @Test
    fun `return validation blocks negative refunds walkin credit adjustment and excess customer credit`() {
        val store = DemoMarketsStore(clock = { 1_700_000_000_000L })
        val juice = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_JUICE_ID }
        val oil = store.getProducts().first { it.id == ReferenceScenario.PRODUCT_OIL_ID }

        // Walk-in cash sale
        val walkIn = (store.recordSale(
            idempotencyKey = "ret-walkin",
            lines = listOf(SaleLine(juice.id, juice.name, 4L, IqdAmount(1_500L), juice.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(6_000L)),
            customerId = null,
            note = "walk-in",
            allowNegativeStockOverride = false,
        ) as DomainResult.Success).value

        val beforeWalkIn = store.snapshot.value

        // Negative cash refund masked by inflated credit adjustment
        val negCash = store.recordReturn(
            idempotencyKey = "ret-neg-cash",
            originalInvoiceId = walkIn.id,
            lines = listOf(ReturnLine(juice.id, juice.name, 2L, IqdAmount(1_500L), juice.averageCostMicros)),
            refundCashIqd = IqdAmount(-1_000L),
            refundCreditAdjustmentIqd = IqdAmount(4_000L),
            reason = "negative cash",
        )
        assertTrue(negCash is DomainResult.Error && negCash.error is DomainError.InvalidReturn)
        assertEquals(beforeWalkIn, store.snapshot.value)

        // Negative credit adjustment masked by inflated cash refund
        val negCredit = store.recordReturn(
            idempotencyKey = "ret-neg-credit",
            originalInvoiceId = walkIn.id,
            lines = listOf(ReturnLine(juice.id, juice.name, 2L, IqdAmount(1_500L), juice.averageCostMicros)),
            refundCashIqd = IqdAmount(4_000L),
            refundCreditAdjustmentIqd = IqdAmount(-1_000L),
            reason = "negative credit",
        )
        assertTrue(negCredit is DomainResult.Error && negCredit.error is DomainError.InvalidReturn)
        assertEquals(beforeWalkIn, store.snapshot.value)

        // Credit adjustment on walk-in invoice (no customer attached)
        val walkInCredit = store.recordReturn(
            idempotencyKey = "ret-walkin-credit",
            originalInvoiceId = walkIn.id,
            lines = listOf(ReturnLine(juice.id, juice.name, 2L, IqdAmount(1_500L), juice.averageCostMicros)),
            refundCashIqd = IqdAmount.ZERO,
            refundCreditAdjustmentIqd = IqdAmount(3_000L),
            reason = "no customer",
        )
        assertTrue(walkInCredit is DomainResult.Error && walkInCredit.error is DomainError.InvalidReturn)
        assertEquals(beforeWalkIn, store.snapshot.value)

        // Credit sale to Abu Mohammed then pay off his entire debt so remaining debt = 0
        val creditSale = (store.recordSale(
            idempotencyKey = "ret-cust-sale",
            lines = listOf(SaleLine(oil.id, oil.name, 2L, IqdAmount(3_500L), oil.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CREDIT, creditIqd = IqdAmount(7_000L)),
            customerId = ReferenceScenario.CUSTOMER_ABU_MOHAMMED_ID,
            note = "credit sale",
            allowNegativeStockOverride = false,
        ) as DomainResult.Success).value
        // Opening debt 50,000 + 7,000 = 57,000; collect full 57,000
        store.collectDebt("col-full", ReferenceScenario.CUSTOMER_ABU_MOHAMMED_ID, IqdAmount(57_000L), "paid all")
        val beforeExcess = store.snapshot.value

        val excessCredit = store.recordReturn(
            idempotencyKey = "ret-excess-credit",
            originalInvoiceId = creditSale.id,
            lines = listOf(ReturnLine(oil.id, oil.name, 1L, IqdAmount(3_500L), oil.averageCostMicros)),
            refundCashIqd = IqdAmount.ZERO,
            refundCreditAdjustmentIqd = IqdAmount(3_500L),
            reason = "debt already zero",
        )
        assertTrue(excessCredit is DomainResult.Error && excessCredit.error is DomainError.InvalidReturn)
        assertEquals(beforeExcess, store.snapshot.value)
    }
}
