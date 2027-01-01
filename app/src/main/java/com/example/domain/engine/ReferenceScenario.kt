package com.example.domain.engine

import com.example.domain.model.CostMicroIqd
import com.example.domain.model.DomainError
import com.example.domain.model.DomainResult
import com.example.domain.model.ExchangeRate
import com.example.domain.model.IqdAmount
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReturnLine
import com.example.domain.model.SaleLine
import com.example.domain.model.SalePaymentBreakdown
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.UsdAmount
import com.example.domain.repository.CashboxRepository
import com.example.domain.repository.CustomersRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PurchasesRepository
import com.example.domain.repository.ReturnsRepository
import com.example.domain.repository.SalesRepository
import com.example.domain.repository.ShiftsRepository
import com.example.domain.repository.StoreStateRepository

/**
 * Executable verification of Section 6 (Full Workday Reference Scenario) from the
 * Markets OS founding document. Runs all 12 transactions strictly through repository contracts.
 */
data class ScenarioCheckItem(
    val labelAr: String,
    val expectedAr: String,
    val actualAr: String,
    val matched: Boolean,
)

data class ScenarioVerificationReport(
    val checks: List<ScenarioCheckItem>,
    val balanceSheetBalanced: Boolean,
) {
    val allPassed: Boolean
        get() = balanceSheetBalanced && checks.all { it.matched }
}

object ReferenceScenario {

    const val PRODUCT_JUICE_ID = "prod-juice"
    const val PRODUCT_RICE_ID = "prod-rice"
    const val PRODUCT_OIL_ID = "prod-oil"
    const val CUSTOMER_ABU_MOHAMMED_ID = "cust-abu-mohammed"
    const val SUPPLIER_MAIN_ID = "supp-main"

    fun execute(
        storeRepo: StoreStateRepository,
        inventoryRepo: InventoryRepository,
        salesRepo: SalesRepository,
        customersRepo: CustomersRepository,
        returnsRepo: ReturnsRepository,
        purchasesRepo: PurchasesRepository,
        cashboxRepo: CashboxRepository,
        shiftsRepo: ShiftsRepository,
        approveShortageAsLoss: Boolean = true,
    ): DomainResult<ScenarioVerificationReport> {
        storeRepo.resetDemoData()

        val products = inventoryRepo.getProducts().associateBy { it.id }
        val juice = products[PRODUCT_JUICE_ID] ?: return DomainResult.Error(DomainError.NotFound("عصير"))
        val rice = products[PRODUCT_RICE_ID] ?: return DomainResult.Error(DomainError.NotFound("رز 1 كغم"))
        val oil = products[PRODUCT_OIL_ID] ?: return DomainResult.Error(DomainError.NotFound("زيت"))

        // 1. Sell 10 juice + 4 rice cash = 25,000 IQD
        val tx1 = salesRepo.recordSale(
            idempotencyKey = "ref-tx-1",
            lines = listOf(
                SaleLine(juice.id, juice.name, 10L, IqdAmount(1_500L), juice.averageCostMicros),
                SaleLine(rice.id, rice.name, 4L, IqdAmount(2_500L), rice.averageCostMicros),
            ),
            payment = SalePaymentBreakdown(method = PaymentMethod.CASH, iqdReceived = IqdAmount(25_000L)),
            customerId = null,
            note = "سيناريو 1: بيع نقدي",
            allowNegativeStockOverride = false,
        )
        val invoice1 = (tx1 as? DomainResult.Success)?.value ?: return tx1 as DomainResult.Error

        // 2. Sell 4 oil to Abu Mohammed on credit = 14,000 IQD
        val tx2 = salesRepo.recordSale(
            idempotencyKey = "ref-tx-2",
            lines = listOf(SaleLine(oil.id, oil.name, 4L, IqdAmount(3_500L), oil.averageCostMicros)),
            payment = SalePaymentBreakdown(method = PaymentMethod.CREDIT, creditIqd = IqdAmount(14_000L)),
            customerId = CUSTOMER_ABU_MOHAMMED_ID,
            note = "سيناريو 2: بيع آجل إلى أبو محمد",
            allowNegativeStockOverride = false,
        )
        if (tx2 is DomainResult.Error) return tx2

        // 3. Abu Mohammed pays 20,000 IQD cash debt collection
        val tx3 = customersRepo.collectDebt(
            idempotencyKey = "ref-tx-3",
            customerId = CUSTOMER_ABU_MOHAMMED_ID,
            amountIqd = IqdAmount(20_000L),
            note = "سيناريو 3: تسديد جزء من الدين",
        )
        if (tx3 is DomainResult.Error) return tx3

        // 4. Cash return from invoice 1: 2 intact juice units = 3,000 IQD
        val tx4 = returnsRepo.recordReturn(
            idempotencyKey = "ref-tx-4",
            originalInvoiceId = invoice1.id,
            lines = listOf(
                ReturnLine(
                    productId = juice.id,
                    productName = juice.name,
                    quantity = 2L,
                    unitSalePriceIqd = IqdAmount(1_500L),
                    unitCostAtOriginalSaleMicros = CostMicroIqd.fromWholeIqd(1_000L),
                    isResellable = true,
                ),
            ),
            refundCashIqd = IqdAmount(3_000L),
            refundCreditAdjustmentIqd = IqdAmount.ZERO,
            reason = "سيناريو 4: مرتجع نقدي من الفاتورة الأولى",
        )
        if (tx4 is DomainResult.Error) return tx4

        // 5. Purchase 46 rice @ 2,200 IQD on account = 101,200 IQD
        val tx5 = purchasesRepo.recordPurchase(
            idempotencyKey = "ref-tx-5",
            supplierId = SUPPLIER_MAIN_ID,
            lines = listOf(
                com.example.domain.model.PurchaseLine(rice.id, rice.name, 46L, IqdAmount(2_200L)),
            ),
            paidCashIqd = IqdAmount.ZERO,
            note = "سيناريو 5: شراء رز على الحساب",
        )
        if (tx5 is DomainResult.Error) return tx5

        // 6. Pay 60,000 IQD cash to supplier
        val tx6 = purchasesRepo.paySupplier(
            idempotencyKey = "ref-tx-6",
            supplierId = SUPPLIER_MAIN_ID,
            amountIqd = IqdAmount(60_000L),
            note = "سيناريو 6: سداد نقدي للمورد",
        )
        if (tx6 is DomainResult.Error) return tx6

        // Re-fetch updated rice cost (must now be 2,100 IQD!)
        val updatedProducts = inventoryRepo.getProducts().associateBy { it.id }
        val updatedRice = updatedProducts[PRODUCT_RICE_ID] ?: return DomainResult.Error(DomainError.NotFound("رز"))
        val updatedOil = updatedProducts[PRODUCT_OIL_ID] ?: return DomainResult.Error(DomainError.NotFound("زيت"))

        // 7. Sell 6 rice + 2 oil = 22,000 IQD; customer pays $20, receives 8,000 IQD change
        val tx7 = salesRepo.recordSale(
            idempotencyKey = "ref-tx-7",
            lines = listOf(
                SaleLine(updatedRice.id, updatedRice.name, 6L, IqdAmount(2_500L), updatedRice.averageCostMicros),
                SaleLine(updatedOil.id, updatedOil.name, 2L, IqdAmount(3_500L), updatedOil.averageCostMicros),
            ),
            payment = SalePaymentBreakdown(
                method = PaymentMethod.MIXED,
                usdReceived = UsdAmount.fromDollars(20L),
                iqdChangeGiven = IqdAmount(8_000L),
            ),
            customerId = null,
            note = "سيناريو 7: دفع بالدولار مع باقي دينار",
            allowNegativeStockOverride = false,
        )
        if (tx7 is DomainResult.Error) return tx7

        // 8. Exchange $10 USD -> 15,000 IQD
        val tx8 = cashboxRepo.exchangeUsdToIqd(
            idempotencyKey = "ref-tx-8",
            usdAmount = UsdAmount.fromDollars(10L),
            rateOverride = ExchangeRate(1_500L),
            description = "سيناريو 8: تصريف 10 دولار",
        )
        if (tx8 is DomainResult.Error) return tx8

        // 9. Pay electricity 10,000 IQD
        val tx9 = cashboxRepo.recordOperatingExpense(
            idempotencyKey = "ref-tx-9",
            amountIqd = IqdAmount(10_000L),
            description = "سيناريو 9: فاتورة كهرباء",
        )
        if (tx9 is DomainResult.Error) return tx9

        // 10. Owner withdrawal 25,000 IQD
        val tx10 = cashboxRepo.recordOwnerWithdrawal(
            idempotencyKey = "ref-tx-10",
            amountIqd = IqdAmount(25_000L),
            description = "سيناريو 10: سحب المالك",
        )
        if (tx10 is DomainResult.Error) return tx10

        // 11. Electronic sale: 6 juice = 9,000 IQD
        val updatedJuice = inventoryRepo.getProducts().first { it.id == PRODUCT_JUICE_ID }
        val tx11 = salesRepo.recordSale(
            idempotencyKey = "ref-tx-11",
            lines = listOf(
                SaleLine(updatedJuice.id, updatedJuice.name, 6L, IqdAmount(1_500L), updatedJuice.averageCostMicros),
            ),
            payment = SalePaymentBreakdown(method = PaymentMethod.ELECTRONIC, electronicIqd = IqdAmount(9_000L)),
            customerId = null,
            note = "سيناريو 11: بيع إلكتروني",
            allowNegativeStockOverride = false,
        )
        if (tx11 is DomainResult.Error) return tx11

        // 12. Close shift: actual counted 53,000 IQD and $10
        val tx12 = shiftsRepo.closeShift(
            idempotencyKey = "ref-tx-12",
            countedIqd = IqdAmount(53_000L),
            countedUsd = UsdAmount.fromDollars(10L),
        )
        val closedShift = (tx12 as? DomainResult.Success)?.value ?: return tx12 as DomainResult.Error

        if (approveShortageAsLoss) {
            val approve = shiftsRepo.approveShiftShortageAsLoss(
                idempotencyKey = "ref-tx-12-approve",
                shiftId = closedShift.id,
            )
            if (approve is DomainResult.Error) return approve
        }

        storeRepo.markScenarioExecuted()
        return DomainResult.Success(verify(storeRepo.snapshot.value, approveShortageAsLoss))
    }

    fun verify(snapshot: StoreSnapshot, shortageApproved: Boolean): ScenarioVerificationReport {
        val juice = snapshot.products.firstOrNull { it.id == PRODUCT_JUICE_ID }
        val rice = snapshot.products.firstOrNull { it.id == PRODUCT_RICE_ID }
        val oil = snapshot.products.firstOrNull { it.id == PRODUCT_OIL_ID }
        val abuMohammed = snapshot.customers.firstOrNull { it.id == CUSTOMER_ABU_MOHAMMED_ID }
        val supplier = snapshot.suppliers.firstOrNull { it.id == SUPPLIER_MAIN_ID }
        val closedShift = snapshot.shifts.firstOrNull { it.countedIqd != null }

        val expectedIqdBox = if (shortageApproved) IqdAmount(53_000L) else IqdAmount(54_000L)
        val expectedNetResult = if (shortageApproved) IqdAmount(3_400L) else IqdAmount(4_400L)

        val checks = listOf(
            checkIqd("صافي المبيعات", IqdAmount(67_000L), snapshot.netSalesIqd),
            checkIqd("المبيعات النقدية الصافية", IqdAmount(44_000L), snapshot.netCashSalesIqd),
            checkIqd("المبيعات الآجلة", IqdAmount(14_000L), snapshot.creditSalesIqd),
            checkIqd("المبيعات الإلكترونية", IqdAmount(9_000L), snapshot.electronicSalesIqd),
            checkIqd("تكلفة البضاعة المباعة (COGS)", IqdAmount(52_600L), snapshot.netCogsIqd),
            checkIqd("الربح الإجمالي", IqdAmount(14_400L), snapshot.grossProfitIqd),
            checkIqd("النتيجة بعد الكهرباء", IqdAmount(4_400L), snapshot.operatingProfitIqd),
            checkIqd("عجز الصندوق (قبل/بعد الاعتماد)", IqdAmount(-1_000L), closedShift?.iqdVariance ?: IqdAmount.ZERO),
            checkIqd(
                if (shortageApproved) "النتيجة بعد اعتماد العجز" else "النتيجة قبل اعتماد العجز",
                expectedNetResult,
                snapshot.netResultAfterShortageIqd,
            ),
            checkIqd("صندوق الدينار المتوقع", IqdAmount(54_000L), closedShift?.expectedIqd ?: IqdAmount.ZERO),
            checkIqd(
                if (shortageApproved) "صندوق الدينار الفعلي المعتمد" else "صندوق الدينار الدفتري",
                expectedIqdBox,
                snapshot.cashboxIqd,
            ),
            ScenarioCheckItem(
                labelAr = "صندوق الدولار",
                expectedAr = UsdAmount.fromDollars(10L).formatUsd(),
                actualAr = snapshot.cashboxUsd.formatUsd(),
                matched = snapshot.cashboxUsd == UsdAmount.fromDollars(10L),
            ),
            checkIqd("التحصيل الإلكتروني", IqdAmount(9_000L), snapshot.electronicCollectionIqd),
            checkIqd("دين أبو محمد المتبقي", IqdAmount(44_000L), abuMohammed?.debtBalanceIqd ?: IqdAmount.ZERO),
            checkIqd("المستحق للمورد", IqdAmount(141_200L), supplier?.payableBalanceIqd ?: IqdAmount.ZERO),
            checkIqd("إجمالي قيمة المخزون الختامي", IqdAmount(248_600L), snapshot.totalInventoryValueIqd),
            ScenarioCheckItem(
                labelAr = "عصير (كمية / تكلفة)",
                expectedAr = "26 × 1,000 د.ع",
                actualAr = "${juice?.quantityOnHand ?: 0} × ${juice?.averageCostMicros?.formatArabic() ?: "0"}",
                matched = juice?.quantityOnHand == 26L && juice.averageCostMicros == CostMicroIqd.fromWholeIqd(1_000L),
            ),
            ScenarioCheckItem(
                labelAr = "رز 1 كغم (كمية / متوسط مرجح)",
                expectedAr = "86 × 2,100 د.ع",
                actualAr = "${rice?.quantityOnHand ?: 0} × ${rice?.averageCostMicros?.formatArabic() ?: "0"}",
                matched = rice?.quantityOnHand == 86L && rice.averageCostMicros == CostMicroIqd.fromWholeIqd(2_100L),
            ),
            ScenarioCheckItem(
                labelAr = "زيت (كمية / تكلفة)",
                expectedAr = "14 × 3,000 د.ع",
                actualAr = "${oil?.quantityOnHand ?: 0} × ${oil?.averageCostMicros?.formatArabic() ?: "0"}",
                matched = oil?.quantityOnHand == 14L && oil.averageCostMicros == CostMicroIqd.fromWholeIqd(3_000L),
            ),
        )

        return ScenarioVerificationReport(
            checks = checks,
            balanceSheetBalanced = snapshot.balanceSheetBalanced,
        )
    }

    private fun checkIqd(label: String, expected: IqdAmount, actual: IqdAmount): ScenarioCheckItem =
        ScenarioCheckItem(
            labelAr = label,
            expectedAr = expected.formatArabic(),
            actualAr = actual.formatArabic(),
            matched = expected == actual,
        )
}
