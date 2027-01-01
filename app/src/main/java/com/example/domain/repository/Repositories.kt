package com.example.domain.repository

import com.example.domain.model.AuditEntry
import com.example.domain.model.CashMovement
import com.example.domain.model.CashboxType
import com.example.domain.model.Customer
import com.example.domain.model.DomainResult
import com.example.domain.model.ExchangeRate
import com.example.domain.model.InventoryMovement
import com.example.domain.model.IqdAmount
import com.example.domain.model.PartyLedgerEntry
import com.example.domain.model.Product
import com.example.domain.model.PurchaseInvoice
import com.example.domain.model.PurchaseLine
import com.example.domain.model.ReportType
import com.example.domain.model.ReturnLine
import com.example.domain.model.ReturnRecord
import com.example.domain.model.SaleInvoice
import com.example.domain.model.SaleLine
import com.example.domain.model.SalePaymentBreakdown
import com.example.domain.model.ShiftRecord
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.Supplier
import com.example.domain.model.UsdAmount
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.StateFlow

/**
 * Swappable repository contracts for Markets OS.
 *
 * Phase 1 provides an in-memory/snapshot-backed Demo implementation behind these interfaces.
 * Future production phases can replace them with SQLite (Room/SQLDelight + WAL + migrations)
 * strictly inside `data/` without rewriting UI screens or domain rules.
 */

interface StoreStateRepository {
    val snapshot: StateFlow<StoreSnapshot>
    val recoveryWarningMessage: StateFlow<String?>
    fun dismissRecoveryWarning()
    fun resetDemoData()
    fun updateExchangeRate(newRate: ExchangeRate): DomainResult<ExchangeRate>
    fun markScenarioExecuted()
}

interface SalesRepository {
    fun getSales(): List<SaleInvoice>
    fun recordSale(
        idempotencyKey: String,
        lines: List<SaleLine>,
        payment: SalePaymentBreakdown,
        customerId: String?,
        note: String,
        allowNegativeStockOverride: Boolean,
    ): DomainResult<SaleInvoice>
}

interface InventoryRepository {
    fun getProducts(): List<Product>
    fun getMovements(): List<InventoryMovement>
    fun upsertProduct(product: Product): DomainResult<Product>
}

interface PurchasesRepository {
    fun getPurchases(): List<PurchaseInvoice>
    fun getSuppliers(): List<Supplier>
    fun recordPurchase(
        idempotencyKey: String,
        supplierId: String,
        lines: List<PurchaseLine>,
        paidCashIqd: IqdAmount,
        note: String,
    ): DomainResult<PurchaseInvoice>

    fun paySupplier(
        idempotencyKey: String,
        supplierId: String,
        amountIqd: IqdAmount,
        note: String,
    ): DomainResult<PartyLedgerEntry>
}

interface CustomersRepository {
    fun getCustomers(): List<Customer>
    fun getPartyLedger(): List<PartyLedgerEntry>
    fun addCustomer(name: String, phone: String): DomainResult<Customer>
    fun collectDebt(
        idempotencyKey: String,
        customerId: String,
        amountIqd: IqdAmount,
        note: String,
    ): DomainResult<PartyLedgerEntry>
}

interface ReturnsRepository {
    fun getReturns(): List<ReturnRecord>
    fun recordReturn(
        idempotencyKey: String,
        originalInvoiceId: String,
        lines: List<ReturnLine>,
        refundCashIqd: IqdAmount,
        refundCreditAdjustmentIqd: IqdAmount,
        reason: String,
    ): DomainResult<ReturnRecord>
}

interface CashboxRepository {
    fun getCashMovements(): List<CashMovement>
    fun recordOperatingExpense(
        idempotencyKey: String,
        amountIqd: IqdAmount,
        description: String,
    ): DomainResult<CashMovement>

    fun recordOwnerWithdrawal(
        idempotencyKey: String,
        amountIqd: IqdAmount,
        description: String,
    ): DomainResult<CashMovement>

    fun exchangeUsdToIqd(
        idempotencyKey: String,
        usdAmount: UsdAmount,
        rateOverride: ExchangeRate? = null,
        description: String,
    ): DomainResult<Pair<CashMovement, CashMovement>>

    fun getBalance(box: CashboxType): Pair<IqdAmount, UsdAmount>
}

interface ShiftsRepository {
    fun getShifts(): List<ShiftRecord>
    fun openShift(
        idempotencyKey: String,
        openingIqd: IqdAmount,
        openingUsd: UsdAmount,
    ): DomainResult<ShiftRecord>

    fun closeShift(
        idempotencyKey: String,
        countedIqd: IqdAmount,
        countedUsd: UsdAmount,
    ): DomainResult<ShiftRecord>

    fun approveShiftShortageAsLoss(
        idempotencyKey: String,
        shiftId: String,
    ): DomainResult<ShiftRecord>
}

interface ReportsRepository {
    fun getReportSpecs(): List<ReportType>
}

interface AuditRepository {
    fun getAuditEntries(): List<AuditEntry>
}

interface AuthServicePort {
    fun currentRole(): UserRole
    fun switchRole(role: UserRole): DomainResult<UserRole>
}
