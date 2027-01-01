package com.example.data.demo

import com.example.domain.model.AuditEntry
import com.example.domain.model.CashMovement
import com.example.domain.model.CashMovementType
import com.example.domain.model.CashboxType
import com.example.domain.model.CostMicroIqd
import com.example.domain.model.Customer
import com.example.domain.model.ExchangeRate
import com.example.domain.model.InventoryMovement
import com.example.domain.model.InventoryMovementType
import com.example.domain.model.IqdAmount
import com.example.domain.model.PartyLedgerEntry
import com.example.domain.model.PartyMovementType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Product
import com.example.domain.model.PurchaseInvoice
import com.example.domain.model.PurchaseLine
import com.example.domain.model.ReturnLine
import com.example.domain.model.ReturnRecord
import com.example.domain.model.SaleInvoice
import com.example.domain.model.SaleLine
import com.example.domain.model.SalePaymentBreakdown
import com.example.domain.model.ShiftRecord
import com.example.domain.model.ShiftStatus
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.Supplier
import com.example.domain.model.UsdAmount
import com.example.domain.model.UserAccount
import com.example.domain.model.UserRole
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Schema-versioned JSON codec for persisting [StoreSnapshot] locally using Moshi.
 * Uses flat DTOs with primitive Long fields so value classes serialize deterministically
 * with zero floating-point conversion.
 */
object SnapshotJsonCodec {
    const val CURRENT_SCHEMA_VERSION = 1

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(StoreSnapshotDto::class.java)

    fun encode(snapshot: StoreSnapshot): String = adapter.toJson(snapshot.toDto())

    fun decode(json: String): StoreSnapshot? = runCatching {
        val dto = adapter.fromJson(json) ?: return null
        if (dto.schemaVersion != CURRENT_SCHEMA_VERSION) return null
        if (dto.exchangeRateIqdPerUsd <= 0L) return null
        dto.toDomain()
    }.getOrNull()

    data class StoreSnapshotDto(
        val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
        val storeName: String,
        val exchangeRateIqdPerUsd: Long,
        val currentUser: UserAccountDto,
        val cashboxIqd: Long,
        val cashboxUsdCents: Long,
        val electronicCollectionIqd: Long,
        val openingEquityIqd: Long,
        val products: List<ProductDto>,
        val customers: List<CustomerDto>,
        val suppliers: List<SupplierDto>,
        val sales: List<SaleInvoiceDto>,
        val purchases: List<PurchaseInvoiceDto>,
        val returns: List<ReturnRecordDto>,
        val cashMovements: List<CashMovementDto>,
        val inventoryMovements: List<InventoryMovementDto>,
        val partyLedger: List<PartyLedgerEntryDto>,
        val shifts: List<ShiftRecordDto>,
        val auditLog: List<AuditEntryDto>,
        val scenarioExecuted: Boolean,
        val lastBackupLabel: String,
        val processedIdempotencyKeys: List<String>,
    )

    data class UserAccountDto(val id: String, val displayName: String, val role: String)

    data class ProductDto(
        val id: String,
        val barcode: String?,
        val name: String,
        val category: String,
        val unitLabel: String,
        val quantityOnHand: Long,
        val averageCostMicros: Long,
        val salePriceIqd: Long,
        val lowStockThreshold: Long,
    )

    data class CustomerDto(val id: String, val name: String, val phone: String, val debtBalanceIqd: Long)
    data class SupplierDto(val id: String, val name: String, val phone: String, val payableBalanceIqd: Long)

    data class SaleLineDto(
        val productId: String,
        val productName: String,
        val quantity: Long,
        val unitSalePriceIqd: Long,
        val unitCostAtSaleMicros: Long,
    )

    data class SalePaymentDto(
        val method: String,
        val iqdReceived: Long,
        val usdReceivedCents: Long,
        val iqdChangeGiven: Long,
        val electronicIqd: Long,
        val creditIqd: Long,
    )

    data class SaleInvoiceDto(
        val id: String,
        val invoiceNumber: String,
        val idempotencyKey: String,
        val shiftId: String,
        val createdByUserId: String,
        val createdAtEpochMs: Long,
        val customerId: String?,
        val customerName: String?,
        val lines: List<SaleLineDto>,
        val payment: SalePaymentDto,
        val exchangeRateIqdPerUsd: Long,
        val totalIqd: Long,
        val totalCogsIqd: Long,
        val note: String,
    )

    data class PurchaseLineDto(
        val productId: String,
        val productName: String,
        val quantity: Long,
        val unitPurchaseCostIqd: Long,
    )

    data class PurchaseInvoiceDto(
        val id: String,
        val invoiceNumber: String,
        val idempotencyKey: String,
        val shiftId: String,
        val createdByUserId: String,
        val createdAtEpochMs: Long,
        val supplierId: String,
        val supplierName: String,
        val lines: List<PurchaseLineDto>,
        val paidCashIqd: Long,
        val creditIqd: Long,
        val totalIqd: Long,
        val note: String,
    )

    data class ReturnLineDto(
        val productId: String,
        val productName: String,
        val quantity: Long,
        val unitSalePriceIqd: Long,
        val unitCostAtOriginalSaleMicros: Long,
        val isResellable: Boolean,
    )

    data class ReturnRecordDto(
        val id: String,
        val returnNumber: String,
        val originalInvoiceId: String,
        val originalInvoiceNumber: String,
        val idempotencyKey: String,
        val shiftId: String,
        val createdByUserId: String,
        val createdAtEpochMs: Long,
        val lines: List<ReturnLineDto>,
        val refundCashIqd: Long,
        val refundCreditAdjustmentIqd: Long,
        val totalRefundIqd: Long,
        val totalCogsReversalIqd: Long,
        val reason: String,
    )

    data class CashMovementDto(
        val id: String,
        val referenceId: String,
        val cashbox: String,
        val type: String,
        val signedIqdAmount: Long,
        val signedUsdCents: Long,
        val exchangeRateIqdPerUsd: Long,
        val description: String,
        val createdByUserId: String,
        val shiftId: String,
        val createdAtEpochMs: Long,
    )

    data class InventoryMovementDto(
        val id: String,
        val referenceId: String,
        val productId: String,
        val productName: String,
        val type: String,
        val signedQuantity: Long,
        val unitCostMicros: Long,
        val balanceAfterQuantity: Long,
        val averageCostAfterMicros: Long,
        val createdByUserId: String,
        val shiftId: String,
        val createdAtEpochMs: Long,
    )

    data class PartyLedgerEntryDto(
        val id: String,
        val partyId: String,
        val partyName: String,
        val isSupplier: Boolean,
        val referenceId: String,
        val type: String,
        val signedAmountIqd: Long,
        val description: String,
        val createdByUserId: String,
        val createdAtEpochMs: Long,
    )

    data class ShiftRecordDto(
        val id: String,
        val shiftNumber: String,
        val responsibleUserId: String,
        val responsibleUserName: String,
        val status: String,
        val openedAtEpochMs: Long,
        val closedAtEpochMs: Long?,
        val openingIqd: Long,
        val openingUsdCents: Long,
        val expectedIqd: Long,
        val expectedUsdCents: Long,
        val countedIqd: Long?,
        val countedUsdCents: Long?,
        val shortageApprovedAsLoss: Boolean,
    )

    data class AuditEntryDto(
        val id: String,
        val actionTitle: String,
        val entityRef: String,
        val actorName: String,
        val actorRole: String,
        val details: String,
        val createdAtEpochMs: Long,
    )

    private fun StoreSnapshot.toDto() = StoreSnapshotDto(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        storeName = storeName,
        exchangeRateIqdPerUsd = exchangeRate.iqdPerUsd,
        currentUser = UserAccountDto(currentUser.id, currentUser.displayName, currentUser.role.name),
        cashboxIqd = cashboxIqd.value,
        cashboxUsdCents = cashboxUsd.cents,
        electronicCollectionIqd = electronicCollectionIqd.value,
        openingEquityIqd = openingEquityIqd.value,
        products = products.map {
            ProductDto(
                id = it.id,
                barcode = it.barcode,
                name = it.name,
                category = it.category,
                unitLabel = it.unitLabel,
                quantityOnHand = it.quantityOnHand,
                averageCostMicros = it.averageCostMicros.micros,
                salePriceIqd = it.salePriceIqd.value,
                lowStockThreshold = it.lowStockThreshold,
            )
        },
        customers = customers.map { CustomerDto(it.id, it.name, it.phone, it.debtBalanceIqd.value) },
        suppliers = suppliers.map { SupplierDto(it.id, it.name, it.phone, it.payableBalanceIqd.value) },
        sales = sales.map { s ->
            SaleInvoiceDto(
                id = s.id,
                invoiceNumber = s.invoiceNumber,
                idempotencyKey = s.idempotencyKey,
                shiftId = s.shiftId,
                createdByUserId = s.createdByUserId,
                createdAtEpochMs = s.createdAtEpochMs,
                customerId = s.customerId,
                customerName = s.customerName,
                lines = s.lines.map {
                    SaleLineDto(it.productId, it.productName, it.quantity, it.unitSalePriceIqd.value, it.unitCostAtSaleMicros.micros)
                },
                payment = SalePaymentDto(
                    method = s.payment.method.name,
                    iqdReceived = s.payment.iqdReceived.value,
                    usdReceivedCents = s.payment.usdReceived.cents,
                    iqdChangeGiven = s.payment.iqdChangeGiven.value,
                    electronicIqd = s.payment.electronicIqd.value,
                    creditIqd = s.payment.creditIqd.value,
                ),
                exchangeRateIqdPerUsd = s.exchangeRate.iqdPerUsd,
                totalIqd = s.totalIqd.value,
                totalCogsIqd = s.totalCogsIqd.value,
                note = s.note,
            )
        },
        purchases = purchases.map { p ->
            PurchaseInvoiceDto(
                id = p.id,
                invoiceNumber = p.invoiceNumber,
                idempotencyKey = p.idempotencyKey,
                shiftId = p.shiftId,
                createdByUserId = p.createdByUserId,
                createdAtEpochMs = p.createdAtEpochMs,
                supplierId = p.supplierId,
                supplierName = p.supplierName,
                lines = p.lines.map { PurchaseLineDto(it.productId, it.productName, it.quantity, it.unitPurchaseCostIqd.value) },
                paidCashIqd = p.paidCashIqd.value,
                creditIqd = p.creditIqd.value,
                totalIqd = p.totalIqd.value,
                note = p.note,
            )
        },
        returns = returns.map { r ->
            ReturnRecordDto(
                id = r.id,
                returnNumber = r.returnNumber,
                originalInvoiceId = r.originalInvoiceId,
                originalInvoiceNumber = r.originalInvoiceNumber,
                idempotencyKey = r.idempotencyKey,
                shiftId = r.shiftId,
                createdByUserId = r.createdByUserId,
                createdAtEpochMs = r.createdAtEpochMs,
                lines = r.lines.map {
                    ReturnLineDto(
                        it.productId,
                        it.productName,
                        it.quantity,
                        it.unitSalePriceIqd.value,
                        it.unitCostAtOriginalSaleMicros.micros,
                        it.isResellable,
                    )
                },
                refundCashIqd = r.refundCashIqd.value,
                refundCreditAdjustmentIqd = r.refundCreditAdjustmentIqd.value,
                totalRefundIqd = r.totalRefundIqd.value,
                totalCogsReversalIqd = r.totalCogsReversalIqd.value,
                reason = r.reason,
            )
        },
        cashMovements = cashMovements.map {
            CashMovementDto(
                it.id,
                it.referenceId,
                it.cashbox.name,
                it.type.name,
                it.signedIqdAmount.value,
                it.signedUsdAmount.cents,
                it.exchangeRateSnapshot.iqdPerUsd,
                it.description,
                it.createdByUserId,
                it.shiftId,
                it.createdAtEpochMs,
            )
        },
        inventoryMovements = inventoryMovements.map {
            InventoryMovementDto(
                it.id,
                it.referenceId,
                it.productId,
                it.productName,
                it.type.name,
                it.signedQuantity,
                it.unitCostMicros.micros,
                it.balanceAfterQuantity,
                it.averageCostAfterMicros.micros,
                it.createdByUserId,
                it.shiftId,
                it.createdAtEpochMs,
            )
        },
        partyLedger = partyLedger.map {
            PartyLedgerEntryDto(
                it.id,
                it.partyId,
                it.partyName,
                it.isSupplier,
                it.referenceId,
                it.type.name,
                it.signedAmountIqd.value,
                it.description,
                it.createdByUserId,
                it.createdAtEpochMs,
            )
        },
        shifts = shifts.map {
            ShiftRecordDto(
                it.id,
                it.shiftNumber,
                it.responsibleUserId,
                it.responsibleUserName,
                it.status.name,
                it.openedAtEpochMs,
                it.closedAtEpochMs,
                it.openingIqd.value,
                it.openingUsd.cents,
                it.expectedIqd.value,
                it.expectedUsd.cents,
                it.countedIqd?.value,
                it.countedUsd?.cents,
                it.shortageApprovedAsLoss,
            )
        },
        auditLog = auditLog.map {
            AuditEntryDto(it.id, it.actionTitle, it.entityRef, it.actorName, it.actorRole.name, it.details, it.createdAtEpochMs)
        },
        scenarioExecuted = scenarioExecuted,
        lastBackupLabel = lastBackupLabel,
        processedIdempotencyKeys = processedIdempotencyKeys.toList(),
    )

    private fun StoreSnapshotDto.toDomain() = StoreSnapshot(
        storeName = storeName,
        exchangeRate = ExchangeRate(exchangeRateIqdPerUsd),
        currentUser = UserAccount(currentUser.id, currentUser.displayName, UserRole.valueOf(currentUser.role)),
        cashboxIqd = IqdAmount(cashboxIqd),
        cashboxUsd = UsdAmount(cashboxUsdCents),
        electronicCollectionIqd = IqdAmount(electronicCollectionIqd),
        openingEquityIqd = IqdAmount(openingEquityIqd),
        products = products.map {
            Product(
                id = it.id,
                barcode = it.barcode,
                name = it.name,
                category = it.category,
                unitLabel = it.unitLabel,
                quantityOnHand = it.quantityOnHand,
                averageCostMicros = CostMicroIqd(it.averageCostMicros),
                salePriceIqd = IqdAmount(it.salePriceIqd),
                lowStockThreshold = it.lowStockThreshold,
            )
        },
        customers = customers.map { Customer(it.id, it.name, it.phone, IqdAmount(it.debtBalanceIqd)) },
        suppliers = suppliers.map { Supplier(it.id, it.name, it.phone, IqdAmount(it.payableBalanceIqd)) },
        sales = sales.map { s ->
            SaleInvoice(
                id = s.id,
                invoiceNumber = s.invoiceNumber,
                idempotencyKey = s.idempotencyKey,
                shiftId = s.shiftId,
                createdByUserId = s.createdByUserId,
                createdAtEpochMs = s.createdAtEpochMs,
                customerId = s.customerId,
                customerName = s.customerName,
                lines = s.lines.map {
                    SaleLine(it.productId, it.productName, it.quantity, IqdAmount(it.unitSalePriceIqd), CostMicroIqd(it.unitCostAtSaleMicros))
                },
                payment = SalePaymentBreakdown(
                    method = PaymentMethod.valueOf(s.payment.method),
                    iqdReceived = IqdAmount(s.payment.iqdReceived),
                    usdReceived = UsdAmount(s.payment.usdReceivedCents),
                    iqdChangeGiven = IqdAmount(s.payment.iqdChangeGiven),
                    electronicIqd = IqdAmount(s.payment.electronicIqd),
                    creditIqd = IqdAmount(s.payment.creditIqd),
                ),
                exchangeRate = ExchangeRate(s.exchangeRateIqdPerUsd),
                totalIqd = IqdAmount(s.totalIqd),
                totalCogsIqd = IqdAmount(s.totalCogsIqd),
                note = s.note,
            )
        },
        purchases = purchases.map { p ->
            PurchaseInvoice(
                id = p.id,
                invoiceNumber = p.invoiceNumber,
                idempotencyKey = p.idempotencyKey,
                shiftId = p.shiftId,
                createdByUserId = p.createdByUserId,
                createdAtEpochMs = p.createdAtEpochMs,
                supplierId = p.supplierId,
                supplierName = p.supplierName,
                lines = p.lines.map { PurchaseLine(it.productId, it.productName, it.quantity, IqdAmount(it.unitPurchaseCostIqd)) },
                paidCashIqd = IqdAmount(p.paidCashIqd),
                creditIqd = IqdAmount(p.creditIqd),
                totalIqd = IqdAmount(p.totalIqd),
                note = p.note,
            )
        },
        returns = returns.map { r ->
            ReturnRecord(
                id = r.id,
                returnNumber = r.returnNumber,
                originalInvoiceId = r.originalInvoiceId,
                originalInvoiceNumber = r.originalInvoiceNumber,
                idempotencyKey = r.idempotencyKey,
                shiftId = r.shiftId,
                createdByUserId = r.createdByUserId,
                createdAtEpochMs = r.createdAtEpochMs,
                lines = r.lines.map {
                    ReturnLine(
                        it.productId,
                        it.productName,
                        it.quantity,
                        IqdAmount(it.unitSalePriceIqd),
                        CostMicroIqd(it.unitCostAtOriginalSaleMicros),
                        it.isResellable,
                    )
                },
                refundCashIqd = IqdAmount(r.refundCashIqd),
                refundCreditAdjustmentIqd = IqdAmount(r.refundCreditAdjustmentIqd),
                totalRefundIqd = IqdAmount(r.totalRefundIqd),
                totalCogsReversalIqd = IqdAmount(r.totalCogsReversalIqd),
                reason = r.reason,
            )
        },
        cashMovements = cashMovements.map {
            CashMovement(
                it.id,
                it.referenceId,
                CashboxType.valueOf(it.cashbox),
                CashMovementType.valueOf(it.type),
                IqdAmount(it.signedIqdAmount),
                UsdAmount(it.signedUsdCents),
                ExchangeRate(it.exchangeRateIqdPerUsd),
                it.description,
                it.createdByUserId,
                it.shiftId,
                it.createdAtEpochMs,
            )
        },
        inventoryMovements = inventoryMovements.map {
            InventoryMovement(
                it.id,
                it.referenceId,
                it.productId,
                it.productName,
                InventoryMovementType.valueOf(it.type),
                it.signedQuantity,
                CostMicroIqd(it.unitCostMicros),
                it.balanceAfterQuantity,
                CostMicroIqd(it.averageCostAfterMicros),
                it.createdByUserId,
                it.shiftId,
                it.createdAtEpochMs,
            )
        },
        partyLedger = partyLedger.map {
            PartyLedgerEntry(
                it.id,
                it.partyId,
                it.partyName,
                it.isSupplier,
                it.referenceId,
                PartyMovementType.valueOf(it.type),
                IqdAmount(it.signedAmountIqd),
                it.description,
                it.createdByUserId,
                it.createdAtEpochMs,
            )
        },
        shifts = shifts.map {
            ShiftRecord(
                it.id,
                it.shiftNumber,
                it.responsibleUserId,
                it.responsibleUserName,
                ShiftStatus.valueOf(it.status),
                it.openedAtEpochMs,
                it.closedAtEpochMs,
                IqdAmount(it.openingIqd),
                UsdAmount(it.openingUsdCents),
                IqdAmount(it.expectedIqd),
                UsdAmount(it.expectedUsdCents),
                it.countedIqd?.let { v -> IqdAmount(v) },
                it.countedUsdCents?.let { v -> UsdAmount(v) },
                it.shortageApprovedAsLoss,
            )
        },
        auditLog = auditLog.map {
            AuditEntry(it.id, it.actionTitle, it.entityRef, it.actorName, UserRole.valueOf(it.actorRole), it.details, it.createdAtEpochMs)
        },
        scenarioExecuted = scenarioExecuted,
        lastBackupLabel = lastBackupLabel,
        processedIdempotencyKeys = processedIdempotencyKeys.toSet(),
    )
}
