package com.example.data.demo

import com.example.domain.engine.ReferenceScenario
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
import com.example.domain.model.Product
import com.example.domain.model.ShiftRecord
import com.example.domain.model.ShiftStatus
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.Supplier
import com.example.domain.model.UsdAmount
import com.example.domain.model.UserAccount
import com.example.domain.model.UserRole

/**
 * Opening dataset aligned exactly with Section 6 of the Markets OS founding document:
 * - IQD Cashbox: 100,000 IQD
 * - USD Cashbox: $0
 * - Electronic Collection: 0 IQD
 * - Customer (أبو محمد): 50,000 IQD debt
 * - Supplier Payable: 100,000 IQD
 * - Opening Stock: 40 Juice (1,000 cost / 1,500 sell), 50 Rice (2,000 cost / 2,500 sell), 20 Oil (3,000 cost / 3,500 sell)
 *   Total Assets = 100k + 50k + 200k = 350,000 IQD | Liabilities = 100,000 IQD | Opening Equity = 250,000 IQD.
 */
object IraqiMarketSeed {

    val ownerAccount = UserAccount(id = "user-owner", displayName = "أحمد (المالك)", role = UserRole.OWNER)
    val cashierAccount = UserAccount(id = "user-cashier", displayName = "علي (الكاشير)", role = UserRole.CASHIER)

    fun createOpeningSnapshot(
        currentUser: UserAccount = ownerAccount,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): StoreSnapshot {
        val rate = ExchangeRate.DEFAULT_IRAQ
        val shiftId = "shift-001"

        val products = listOf(
            Product(
                id = ReferenceScenario.PRODUCT_JUICE_ID,
                barcode = "6291001001011",
                name = "عصير",
                category = "مشروبات",
                unitLabel = "قطعة",
                quantityOnHand = 40L,
                averageCostMicros = CostMicroIqd.fromWholeIqd(1_000L),
                salePriceIqd = IqdAmount(1_500L),
                lowStockThreshold = 12L,
            ),
            Product(
                id = ReferenceScenario.PRODUCT_RICE_ID,
                barcode = "6291001002025",
                name = "رز 1 كغم",
                category = "مواد غذائية",
                unitLabel = "كيس",
                quantityOnHand = 50L,
                averageCostMicros = CostMicroIqd.fromWholeIqd(2_000L),
                salePriceIqd = IqdAmount(2_500L),
                lowStockThreshold = 15L,
            ),
            Product(
                id = ReferenceScenario.PRODUCT_OIL_ID,
                barcode = "6291001003039",
                name = "زيت",
                category = "زيوت وطهي",
                unitLabel = "قنينة",
                quantityOnHand = 20L,
                averageCostMicros = CostMicroIqd.fromWholeIqd(3_000L),
                salePriceIqd = IqdAmount(3_500L),
                lowStockThreshold = 8L,
            ),
        )

        val customers = listOf(
            Customer(
                id = ReferenceScenario.CUSTOMER_ABU_MOHAMMED_ID,
                name = "أبو محمد",
                phone = "0770 000 1122",
                debtBalanceIqd = IqdAmount(50_000L),
            ),
        )

        val suppliers = listOf(
            Supplier(
                id = ReferenceScenario.SUPPLIER_MAIN_ID,
                name = "المورد الرئيسي",
                phone = "0780 000 3344",
                payableBalanceIqd = IqdAmount(100_000L),
            ),
        )

        val openingShift = ShiftRecord(
            id = shiftId,
            shiftNumber = "SH-001",
            responsibleUserId = currentUser.id,
            responsibleUserName = currentUser.displayName,
            status = ShiftStatus.OPEN,
            openedAtEpochMs = nowEpochMs,
            openingIqd = IqdAmount(100_000L),
            openingUsd = UsdAmount.ZERO,
            expectedIqd = IqdAmount(100_000L),
            expectedUsd = UsdAmount.ZERO,
        )

        val cashMovements = listOf(
            CashMovement(
                id = "cm-open-iqd",
                referenceId = "OPENING",
                cashbox = CashboxType.IQD_CASH,
                type = CashMovementType.OPENING_BALANCE,
                signedIqdAmount = IqdAmount(100_000L),
                exchangeRateSnapshot = rate,
                description = "رصيد افتتاحي لصندوق الدينار",
                createdByUserId = ownerAccount.id,
                shiftId = shiftId,
                createdAtEpochMs = nowEpochMs,
            ),
        )

        val inventoryMovements = products.map { p ->
            InventoryMovement(
                id = "im-open-${p.id}",
                referenceId = "OPENING",
                productId = p.id,
                productName = p.name,
                type = InventoryMovementType.OPENING,
                signedQuantity = p.quantityOnHand,
                unitCostMicros = p.averageCostMicros,
                balanceAfterQuantity = p.quantityOnHand,
                averageCostAfterMicros = p.averageCostMicros,
                createdByUserId = ownerAccount.id,
                shiftId = shiftId,
                createdAtEpochMs = nowEpochMs,
            )
        }

        val partyLedger = listOf(
            PartyLedgerEntry(
                id = "pl-open-cust",
                partyId = ReferenceScenario.CUSTOMER_ABU_MOHAMMED_ID,
                partyName = "أبو محمد",
                isSupplier = false,
                referenceId = "OPENING",
                type = PartyMovementType.OPENING,
                signedAmountIqd = IqdAmount(50_000L),
                description = "رصيد دين افتتاحي",
                createdByUserId = ownerAccount.id,
                createdAtEpochMs = nowEpochMs,
            ),
            PartyLedgerEntry(
                id = "pl-open-supp",
                partyId = ReferenceScenario.SUPPLIER_MAIN_ID,
                partyName = "المورد الرئيسي",
                isSupplier = true,
                referenceId = "OPENING",
                type = PartyMovementType.OPENING,
                signedAmountIqd = IqdAmount(100_000L),
                description = "رصيد مستحق افتتاحي للمورد",
                createdByUserId = ownerAccount.id,
                createdAtEpochMs = nowEpochMs,
            ),
        )

        val auditLog = listOf(
            AuditEntry(
                id = "audit-init",
                actionTitle = "تأسيس الأرصدة الافتتاحية",
                entityRef = "OPENING",
                actorName = ownerAccount.displayName,
                actorRole = UserRole.OWNER,
                details = "تهيئة بيانات يوم العمل المرجعي (1$ = 1,500 د.ع).",
                createdAtEpochMs = nowEpochMs,
            ),
        )

        return StoreSnapshot(
            storeName = "ميني ماركت النور",
            exchangeRate = rate,
            currentUser = currentUser,
            cashboxIqd = IqdAmount(100_000L),
            cashboxUsd = UsdAmount.ZERO,
            electronicCollectionIqd = IqdAmount.ZERO,
            openingEquityIqd = IqdAmount(250_000L),
            products = products,
            customers = customers,
            suppliers = suppliers,
            sales = emptyList(),
            purchases = emptyList(),
            returns = emptyList(),
            cashMovements = cashMovements,
            inventoryMovements = inventoryMovements,
            partyLedger = partyLedger,
            shifts = listOf(openingShift),
            auditLog = auditLog,
            scenarioExecuted = false,
        )
    }
}
