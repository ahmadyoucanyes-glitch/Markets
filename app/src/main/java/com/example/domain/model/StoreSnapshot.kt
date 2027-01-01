package com.example.domain.model

/**
 * Immutable snapshot representing the entire business state of the store at any point in time.
 * All UI screens and reports derive live metrics strictly from this single source of truth.
 */
data class StoreSnapshot(
    val storeName: String,
    val exchangeRate: ExchangeRate,
    val currentUser: UserAccount,
    val cashboxIqd: IqdAmount,
    val cashboxUsd: UsdAmount,
    val electronicCollectionIqd: IqdAmount,
    val openingEquityIqd: IqdAmount,
    val products: List<Product>,
    val customers: List<Customer>,
    val suppliers: List<Supplier>,
    val sales: List<SaleInvoice>,
    val purchases: List<PurchaseInvoice>,
    val returns: List<ReturnRecord>,
    val cashMovements: List<CashMovement>,
    val inventoryMovements: List<InventoryMovement>,
    val partyLedger: List<PartyLedgerEntry>,
    val shifts: List<ShiftRecord>,
    val auditLog: List<AuditEntry>,
    val scenarioExecuted: Boolean = false,
    val lastBackupLabel: String = "لا توجد نسخة إنتاجية بعد (محاكاة المرحلة 1)",
    val processedIdempotencyKeys: Set<String> = emptySet(),
) {
    val activeShift: ShiftRecord?
        get() = shifts.firstOrNull { it.status == ShiftStatus.OPEN }

    val totalInventoryValueIqd: IqdAmount
        get() = products.fold(IqdAmount.ZERO) { acc, p -> acc + p.inventoryValueIqd }

    val totalCustomerDebtIqd: IqdAmount
        get() = customers.fold(IqdAmount.ZERO) { acc, c -> acc + c.debtBalanceIqd }

    val totalSupplierPayableIqd: IqdAmount
        get() = suppliers.fold(IqdAmount.ZERO) { acc, s -> acc + s.payableBalanceIqd }

    val grossSalesIqd: IqdAmount
        get() = sales.fold(IqdAmount.ZERO) { acc, s -> acc + s.totalIqd }

    val totalReturnsIqd: IqdAmount
        get() = returns.fold(IqdAmount.ZERO) { acc, r -> acc + r.totalRefundIqd }

    val netSalesIqd: IqdAmount
        get() = grossSalesIqd - totalReturnsIqd

    val netCashSalesIqd: IqdAmount
        get() {
            val cashSalesGross = sales.fold(IqdAmount.ZERO) { acc, s ->
                val nonCash = s.payment.creditIqd + s.payment.electronicIqd
                acc + (s.totalIqd - nonCash)
            }
            val cashRefunds = returns.fold(IqdAmount.ZERO) { acc, r -> acc + r.refundCashIqd }
            return cashSalesGross - cashRefunds
        }

    val creditSalesIqd: IqdAmount
        get() = sales.fold(IqdAmount.ZERO) { acc, s -> acc + s.payment.creditIqd }

    val electronicSalesIqd: IqdAmount
        get() = sales.fold(IqdAmount.ZERO) { acc, s -> acc + s.payment.electronicIqd }

    val netCogsIqd: IqdAmount
        get() {
            val grossCogs = sales.fold(IqdAmount.ZERO) { acc, s -> acc + s.totalCogsIqd }
            val reversed = returns.fold(IqdAmount.ZERO) { acc, r -> acc + r.totalCogsReversalIqd }
            return grossCogs - reversed
        }

    val grossProfitIqd: IqdAmount
        get() = netSalesIqd - netCogsIqd

    val operatingExpensesIqd: IqdAmount
        get() = cashMovements
            .filter { it.type == CashMovementType.OPERATING_EXPENSE }
            .fold(IqdAmount.ZERO) { acc, m -> acc + (-m.signedIqdAmount) }

    val ownerWithdrawalsIqd: IqdAmount
        get() = cashMovements
            .filter { it.type == CashMovementType.OWNER_WITHDRAWAL }
            .fold(IqdAmount.ZERO) { acc, m -> acc + (-m.signedIqdAmount) }

    val approvedShortageLossIqd: IqdAmount
        get() = cashMovements
            .filter { it.type == CashMovementType.SHIFT_SHORTAGE_APPROVED }
            .fold(IqdAmount.ZERO) { acc, m -> acc + (-m.signedIqdAmount) }

    val operatingProfitIqd: IqdAmount
        get() = grossProfitIqd - operatingExpensesIqd

    val netResultAfterShortageIqd: IqdAmount
        get() = operatingProfitIqd - approvedShortageLossIqd

    val totalAssetsInIqd: IqdAmount
        get() = cashboxIqd +
            exchangeRate.usdToIqd(cashboxUsd) +
            electronicCollectionIqd +
            totalCustomerDebtIqd +
            totalInventoryValueIqd

    val computedEquityInIqd: IqdAmount
        get() = openingEquityIqd + netResultAfterShortageIqd - ownerWithdrawalsIqd

    val balanceSheetBalanced: Boolean
        get() = totalAssetsInIqd == (totalSupplierPayableIqd + computedEquityInIqd)
}

/**
 * Type-safe domain result wrapper avoiding untyped exceptions in UI/ViewModel layers.
 */
sealed interface DomainResult<out T> {
    data class Success<T>(val value: T) : DomainResult<T>
    data class Error(val error: DomainError) : DomainResult<Nothing>
}

sealed class DomainError(val messageAr: String) {
    data class DuplicateOperation(val key: String) :
        DomainError("تم تسجيل هذه العملية مسبقاً (منع التكرار).")

    data class InsufficientStock(val productName: String, val available: Long, val requested: Long) :
        DomainError("الكمية غير كافية للمنتج ($productName): المتاح $available والمطلوب $requested.")

    data class PermissionDenied(val actionAr: String) :
        DomainError("لا تملك الصلاحية لتنفيذ: $actionAr (يتطلب صلاحية المالك).")

    data class NoOpenShift(val message: String = "لا توجد وردية مفتوحة حالياً.") :
        DomainError(message)

    data class InsufficientCashbox(val cashboxAr: String) :
        DomainError("الرصيد غير كافٍ في $cashboxAr.")

    data class InvalidReturn(val reasonAr: String) :
        DomainError("تعذر تسجيل المرتجع: $reasonAr")

    data class NotFound(val entityAr: String) :
        DomainError("تعذر العثور على $entityAr.")

    data class ValidationFailed(val reasonAr: String) :
        DomainError(reasonAr)
}
