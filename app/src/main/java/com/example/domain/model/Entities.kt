package com.example.domain.model

/**
 * Pure Kotlin domain entities for Markets OS.
 *
 * Design notes for future production migration:
 * - Every entity uses a String UUID identifier (sync & multi-device ready).
 * - Monetary amounts use scaled-integer value classes ([IqdAmount], [CostMicroIqd], [UsdAmount]).
 * - Financial and inventory records follow append-only immutable ledger semantics:
 *   completed invoices are never deleted; corrections use linked reversal entries.
 */

enum class UserRole(val titleAr: String, val canManagePricing: Boolean, val canApproveShortage: Boolean, val canWithdrawAsOwner: Boolean, val canViewProfitReports: Boolean) {
    OWNER(
        titleAr = "المالك",
        canManagePricing = true,
        canApproveShortage = true,
        canWithdrawAsOwner = true,
        canViewProfitReports = true,
    ),
    CASHIER(
        titleAr = "الكاشير",
        canManagePricing = false,
        canApproveShortage = false,
        canWithdrawAsOwner = false,
        canViewProfitReports = false,
    ),
}

data class UserAccount(
    val id: String,
    val displayName: String,
    val role: UserRole,
)

enum class CashboxType(val titleAr: String, val currency: Currency) {
    IQD_CASH("صندوق الدينار", Currency.IQD),
    USD_CASH("صندوق الدولار", Currency.USD),
    ELECTRONIC("التحصيل الإلكتروني", Currency.IQD),
}

enum class PaymentMethod(val titleAr: String) {
    CASH("نقدي"),
    CREDIT("آجل"),
    ELECTRONIC("إلكتروني"),
    MIXED("مختلط"),
}

data class Product(
    val id: String,
    val barcode: String?,
    val name: String,
    val category: String,
    val unitLabel: String = "قطعة",
    val quantityOnHand: Long,
    val averageCostMicros: CostMicroIqd,
    val salePriceIqd: IqdAmount,
    val lowStockThreshold: Long = 10L,
) {
    val inventoryValueIqd: IqdAmount
        get() = averageCostMicros.totalCostForQuantity(quantityOnHand)

    val isLowStock: Boolean
        get() = quantityOnHand <= lowStockThreshold
}

data class Customer(
    val id: String,
    val name: String,
    val phone: String,
    val debtBalanceIqd: IqdAmount,
)

data class Supplier(
    val id: String,
    val name: String,
    val phone: String,
    val payableBalanceIqd: IqdAmount,
)

data class SaleLine(
    val productId: String,
    val productName: String,
    val quantity: Long,
    val unitSalePriceIqd: IqdAmount,
    val unitCostAtSaleMicros: CostMicroIqd,
) {
    val lineTotalIqd: IqdAmount get() = unitSalePriceIqd * quantity
    val lineCogsIqd: IqdAmount get() = unitCostAtSaleMicros.totalCostForQuantity(quantity)
}

data class SalePaymentBreakdown(
    val method: PaymentMethod,
    val iqdReceived: IqdAmount = IqdAmount.ZERO,
    val usdReceived: UsdAmount = UsdAmount.ZERO,
    val iqdChangeGiven: IqdAmount = IqdAmount.ZERO,
    val electronicIqd: IqdAmount = IqdAmount.ZERO,
    val creditIqd: IqdAmount = IqdAmount.ZERO,
)

data class SaleInvoice(
    val id: String,
    val invoiceNumber: String,
    val idempotencyKey: String,
    val shiftId: String,
    val createdByUserId: String,
    val createdAtEpochMs: Long,
    val customerId: String? = null,
    val customerName: String? = null,
    val lines: List<SaleLine>,
    val payment: SalePaymentBreakdown,
    val exchangeRate: ExchangeRate,
    val totalIqd: IqdAmount,
    val totalCogsIqd: IqdAmount,
    val note: String = "",
)

data class PurchaseLine(
    val productId: String,
    val productName: String,
    val quantity: Long,
    val unitPurchaseCostIqd: IqdAmount,
) {
    val lineTotalIqd: IqdAmount get() = unitPurchaseCostIqd * quantity
}

data class PurchaseInvoice(
    val id: String,
    val invoiceNumber: String,
    val idempotencyKey: String,
    val shiftId: String,
    val createdByUserId: String,
    val createdAtEpochMs: Long,
    val supplierId: String,
    val supplierName: String,
    val lines: List<PurchaseLine>,
    val paidCashIqd: IqdAmount,
    val creditIqd: IqdAmount,
    val totalIqd: IqdAmount,
    val note: String = "",
)

data class ReturnLine(
    val productId: String,
    val productName: String,
    val quantity: Long,
    val unitSalePriceIqd: IqdAmount,
    val unitCostAtOriginalSaleMicros: CostMicroIqd,
    val isResellable: Boolean = true,
) {
    val refundTotalIqd: IqdAmount get() = unitSalePriceIqd * quantity
    val cogsReversalIqd: IqdAmount get() = unitCostAtOriginalSaleMicros.totalCostForQuantity(quantity)
}

data class ReturnRecord(
    val id: String,
    val returnNumber: String,
    val originalInvoiceId: String,
    val originalInvoiceNumber: String,
    val idempotencyKey: String,
    val shiftId: String,
    val createdByUserId: String,
    val createdAtEpochMs: Long,
    val lines: List<ReturnLine>,
    val refundCashIqd: IqdAmount,
    val refundCreditAdjustmentIqd: IqdAmount,
    val totalRefundIqd: IqdAmount,
    val totalCogsReversalIqd: IqdAmount,
    val reason: String,
)

enum class CashMovementType(val titleAr: String) {
    OPENING_BALANCE("رصيد افتتاحي"),
    SALE_CASH_IN("مبيعات نقدية"),
    SALE_CHANGE_OUT("باقي للزبون"),
    SALE_ELECTRONIC_IN("تحصيل إلكتروني"),
    DEBT_COLLECTION_IN("تحصيل دين"),
    RETURN_REFUND_OUT("رد نقدي لمرتجع"),
    PURCHASE_PAYMENT_OUT("دفعة مشتريات نقدية"),
    SUPPLIER_PAYMENT_OUT("سداد مورد"),
    FX_EXCHANGE_OUT("تصريف عملات - صادر"),
    FX_EXCHANGE_IN("تصريف عملات - وارد"),
    OPERATING_EXPENSE("مصروف تشغيلي"),
    OWNER_WITHDRAWAL("سحب مالك"),
    SHIFT_SHORTAGE_APPROVED("عجز صندوق معتمد"),
    SHIFT_OVERAGE_APPROVED("زيادة صندوق معتمدة"),
}

data class CashMovement(
    val id: String,
    val referenceId: String,
    val cashbox: CashboxType,
    val type: CashMovementType,
    val signedIqdAmount: IqdAmount = IqdAmount.ZERO,
    val signedUsdAmount: UsdAmount = UsdAmount.ZERO,
    val exchangeRateSnapshot: ExchangeRate,
    val description: String,
    val createdByUserId: String,
    val shiftId: String,
    val createdAtEpochMs: Long,
)

enum class InventoryMovementType(val titleAr: String) {
    OPENING("رصيد افتتاحي"),
    SALE_OUT("بيع"),
    PURCHASE_IN("شراء"),
    RETURN_IN("مرتجع صالح"),
}

data class InventoryMovement(
    val id: String,
    val referenceId: String,
    val productId: String,
    val productName: String,
    val type: InventoryMovementType,
    val signedQuantity: Long,
    val unitCostMicros: CostMicroIqd,
    val balanceAfterQuantity: Long,
    val averageCostAfterMicros: CostMicroIqd,
    val createdByUserId: String,
    val shiftId: String,
    val createdAtEpochMs: Long,
)

enum class PartyMovementType(val titleAr: String) {
    OPENING("رصيد افتتاحي"),
    CREDIT_SALE("بيع آجل"),
    COLLECTION("تحصيل"),
    RETURN_CREDIT("تسوية مرتجع"),
    CREDIT_PURCHASE("شراء آجل"),
    SUPPLIER_PAYMENT("سداد لمورد"),
}

data class PartyLedgerEntry(
    val id: String,
    val partyId: String,
    val partyName: String,
    val isSupplier: Boolean,
    val referenceId: String,
    val type: PartyMovementType,
    val signedAmountIqd: IqdAmount,
    val description: String,
    val createdByUserId: String,
    val createdAtEpochMs: Long,
)

enum class ShiftStatus(val titleAr: String) {
    OPEN("مفتوحة"),
    CLOSED("مغلقة"),
}

data class ShiftRecord(
    val id: String,
    val shiftNumber: String,
    val responsibleUserId: String,
    val responsibleUserName: String,
    val status: ShiftStatus,
    val openedAtEpochMs: Long,
    val closedAtEpochMs: Long? = null,
    val openingIqd: IqdAmount,
    val openingUsd: UsdAmount,
    val expectedIqd: IqdAmount,
    val expectedUsd: UsdAmount,
    val countedIqd: IqdAmount? = null,
    val countedUsd: UsdAmount? = null,
    val shortageApprovedAsLoss: Boolean = false,
) {
    val iqdVariance: IqdAmount?
        get() = countedIqd?.let { it - expectedIqd }

    val usdVariance: UsdAmount?
        get() = countedUsd?.let { it - expectedUsd }
}

data class AuditEntry(
    val id: String,
    val actionTitle: String,
    val entityRef: String,
    val actorName: String,
    val actorRole: UserRole,
    val details: String,
    val createdAtEpochMs: Long,
)

enum class ReportType(val titleAr: String, val summaryAr: String, val drillDownSourceAr: String) {
    SALES(
        titleAr = "تقرير المبيعات",
        summaryAr = "إجمالي وصافي المبيعات مفصّلاً حسب نقدي / آجل / إلكتروني والمرتجعات.",
        drillDownSourceAr = "فواتير البيع وسجل المرتجعات",
    ),
    PROFIT_AND_COGS(
        titleAr = "الأرباح والتكاليف",
        summaryAr = "تكلفة البضاعة المباعة (COGS)، الربح الإجمالي، المصروفات التشغيلية، والعجز المعتمد منفصلاً.",
        drillDownSourceAr = "أسطر الفواتير + المصروفات + عجز الوردية المعتمد",
    ),
    INVENTORY(
        titleAr = "تقييم المخزون",
        summaryAr = "الكميات المتاحة، متوسط التكلفة المرجح المتحرك، إجمالي القيمة، والأصناف المنخفضة.",
        drillDownSourceAr = "حركات المخزون لكل صنف",
    ),
    CUSTOMER_DEBTS(
        titleAr = "ديون العملاء والتحصيلات",
        summaryAr = "أرصدة الذمم المدينة، المبيعات الآجلة، والتحصيلات النقدية (لا تُعدّ مبيعات جديدة).",
        drillDownSourceAr = "كشف حساب كل عميل وحركات التحصيل",
    ),
    SUPPLIER_PAYABLES(
        titleAr = "مستحقات الموردين",
        summaryAr = "فواتير الشراء الآجلة والمدفوعة والرصيد المستحق لكل مورد.",
        drillDownSourceAr = "فواتير المشتريات وسدادات الموردين",
    ),
    CASHBOXES(
        titleAr = "حركة الصناديق والعملات",
        summaryAr = "أرصدة الدينار والدولار والتحصيل الإلكتروني، التصريفات، المصروفات، وسحوبات المالك.",
        drillDownSourceAr = "سجل حركات كل صندوق مستقلاً",
    ),
    SHIFTS(
        titleAr = "الورديات والفروقات",
        summaryAr = "الأرصدة المتوقعة مقابل المعدودة فعلياً والعجز أو الزيادة وحالة اعتماد المالك.",
        drillDownSourceAr = "سجل كل وردية وحركاتها المغلقة",
    ),
}
