package com.example.data.demo

import com.example.domain.engine.AccountingRules
import com.example.domain.model.AuditEntry
import com.example.domain.model.CashMovement
import com.example.domain.model.CashMovementType
import com.example.domain.model.CashboxType
import com.example.domain.model.Customer
import com.example.domain.model.DomainError
import com.example.domain.model.DomainResult
import com.example.domain.model.ExchangeRate
import com.example.domain.model.InventoryMovement
import com.example.domain.model.InventoryMovementType
import com.example.domain.model.IqdAmount
import com.example.domain.model.PartyLedgerEntry
import com.example.domain.model.PartyMovementType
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
import com.example.domain.model.ShiftStatus
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.Supplier
import com.example.domain.model.UsdAmount
import com.example.domain.model.UserRole
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.AuthServicePort
import com.example.domain.repository.CashboxRepository
import com.example.domain.repository.CustomersRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PurchasesRepository
import com.example.domain.repository.ReportsRepository
import com.example.domain.repository.ReturnsRepository
import com.example.domain.repository.SalesRepository
import com.example.domain.repository.ShiftsRepository
import com.example.domain.repository.SnapshotStoragePort
import com.example.domain.repository.StoreStateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Central Reactive Single-Source-of-Truth implementing all Markets OS domain repository contracts.
 *
 * Phase 1 uses this deterministic, in-memory ledger store seeded with Section 6 opening balances.
 * Every mutation validates rules (idempotency, role permissions, negative stock, open shift),
 * updates immutable ledger lists atomically, and emits a new [StoreSnapshot].
 *
 * In production, replace this class with a SQLite (Room/SQLDelight + WAL) implementation inside `data/`
 * without touching ViewModels or Compose screens.
 */
class DemoMarketsStore(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val snapshotStorage: SnapshotStoragePort? = null,
) : StoreStateRepository,
    SalesRepository,
    InventoryRepository,
    PurchasesRepository,
    CustomersRepository,
    ReturnsRepository,
    CashboxRepository,
    ShiftsRepository,
    ReportsRepository,
    AuditRepository,
    AuthServicePort {

    companion object {
        const val SNAPSHOT_STORAGE_KEY = "markets_os_demo_snapshot_v1"
    }

    var recoveredFromCorruptedSnapshot: Boolean = false
        private set

    private val _recoveryWarningMessage = MutableStateFlow<String?>(null)
    override val recoveryWarningMessage: StateFlow<String?> = _recoveryWarningMessage.asStateFlow()

    private val _snapshot = MutableStateFlow(loadInitialSnapshot())
    override val snapshot: StateFlow<StoreSnapshot> = _snapshot.asStateFlow()

    override fun dismissRecoveryWarning() {
        _recoveryWarningMessage.value = null
    }

    private fun loadInitialSnapshot(): StoreSnapshot {
        val raw = snapshotStorage?.loadJson(SNAPSHOT_STORAGE_KEY)
        if (!raw.isNullOrBlank()) {
            val decoded = SnapshotJsonCodec.decode(raw)
            if (decoded != null) return decoded
            // Corrupted or incompatible snapshot: notify user explicitly (never silent) and recover cleanly
            recoveredFromCorruptedSnapshot = true
            _recoveryWarningMessage.value =
                "تعذر استعادة بيانات العمل السابقة بسبب تلف ملف الحفظ المحلي أو عدم توافق إصداره. تم مسح الملف التالف وإعادة النظام إلى حالة افتتاحية نظيفة بأمان."
            snapshotStorage.clear(SNAPSHOT_STORAGE_KEY)
            val fallback = IraqiMarketSeed.createOpeningSnapshot(nowEpochMs = clock())
            val recoveryAudit = AuditEntry(
                id = idGenerator(),
                actionTitle = "استعادة آمنة من ملف بيانات تالف",
                entityRef = "STORAGE-RECOVERY",
                actorName = fallback.currentUser.displayName,
                actorRole = fallback.currentUser.role,
                details = "تعذر قراءة اللقطة المحلية السابقة؛ تمت استعادة الأرصدة الافتتاحية المرجعية بأمان.",
                createdAtEpochMs = clock(),
            )
            return fallback.copy(auditLog = listOf(recoveryAudit) + fallback.auditLog)
        }
        return IraqiMarketSeed.createOpeningSnapshot(nowEpochMs = clock())
    }

    private fun commitState(next: StoreSnapshot) {
        _snapshot.value = next
        snapshotStorage?.saveJson(SNAPSHOT_STORAGE_KEY, SnapshotJsonCodec.encode(next))
    }

    override fun resetDemoData() {
        val currentRole = _snapshot.value.currentUser.role
        val user = if (currentRole == UserRole.OWNER) IraqiMarketSeed.ownerAccount else IraqiMarketSeed.cashierAccount
        recoveredFromCorruptedSnapshot = false
        _recoveryWarningMessage.value = null
        snapshotStorage?.clear(SNAPSHOT_STORAGE_KEY)
        _snapshot.value = IraqiMarketSeed.createOpeningSnapshot(currentUser = user, nowEpochMs = clock())
    }

    override fun markScenarioExecuted() {
        commitState(_snapshot.value.copy(scenarioExecuted = true))
    }

    override fun updateExchangeRate(newRate: ExchangeRate): DomainResult<ExchangeRate> {
        val s = _snapshot.value
        if (!s.currentUser.role.canManagePricing) {
            return DomainResult.Error(DomainError.PermissionDenied("تعديل سعر الصرف"))
        }
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "تعديل سعر الصرف",
            entityRef = "FX-RATE",
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${s.exchangeRate.formatArabic()} ← ${newRate.formatArabic()}",
            createdAtEpochMs = clock(),
        )
        commitState(s.copy(exchangeRate = newRate, auditLog = listOf(audit) + s.auditLog))
        return DomainResult.Success(newRate)
    }

    override fun currentRole(): UserRole = _snapshot.value.currentUser.role

    override fun switchRole(role: UserRole): DomainResult<UserRole> {
        val s = _snapshot.value
        val nextUser = if (role == UserRole.OWNER) IraqiMarketSeed.ownerAccount else IraqiMarketSeed.cashierAccount
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "تبديل الدور التجريبي",
            entityRef = "ROLE",
            actorName = nextUser.displayName,
            actorRole = role,
            details = "الانتقال إلى صلاحية ${role.titleAr}.",
            createdAtEpochMs = clock(),
        )
        commitState(s.copy(currentUser = nextUser, auditLog = listOf(audit) + s.auditLog))
        return DomainResult.Success(role)
    }

    override fun getSales(): List<SaleInvoice> = _snapshot.value.sales
    override fun getProducts(): List<Product> = _snapshot.value.products
    override fun getMovements(): List<InventoryMovement> = _snapshot.value.inventoryMovements
    override fun getPurchases(): List<PurchaseInvoice> = _snapshot.value.purchases
    override fun getSuppliers(): List<Supplier> = _snapshot.value.suppliers
    override fun getCustomers(): List<Customer> = _snapshot.value.customers
    override fun getPartyLedger(): List<PartyLedgerEntry> = _snapshot.value.partyLedger
    override fun getReturns(): List<ReturnRecord> = _snapshot.value.returns
    override fun getCashMovements(): List<CashMovement> = _snapshot.value.cashMovements
    override fun getShifts(): List<ShiftRecord> = _snapshot.value.shifts
    override fun getAuditEntries(): List<AuditEntry> = _snapshot.value.auditLog
    override fun getReportSpecs(): List<ReportType> = ReportType.entries

    override fun getBalance(box: CashboxType): Pair<IqdAmount, UsdAmount> {
        val s = _snapshot.value
        return when (box) {
            CashboxType.IQD_CASH -> s.cashboxIqd to UsdAmount.ZERO
            CashboxType.USD_CASH -> IqdAmount.ZERO to s.cashboxUsd
            CashboxType.ELECTRONIC -> s.electronicCollectionIqd to UsdAmount.ZERO
        }
    }

    override fun upsertProduct(product: Product): DomainResult<Product> {
        val s = _snapshot.value
        if (!s.currentUser.role.canManagePricing) {
            return DomainResult.Error(DomainError.PermissionDenied("إضافة أو تعديل منتج"))
        }
        if (product.name.isBlank()) {
            return DomainResult.Error(DomainError.ValidationFailed("اسم المنتج مطلوب."))
        }
        val exists = s.products.any { it.id == product.id }
        val updatedList = if (exists) {
            s.products.map { if (it.id == product.id) product else it }
        } else {
            s.products + product
        }
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = if (exists) "تعديل منتج" else "إضافة منتج جديد",
            entityRef = product.barcode ?: product.id,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${product.name} · سعر البيع ${product.salePriceIqd.formatArabic()}",
            createdAtEpochMs = clock(),
        )
        commitState(s.copy(products = updatedList, auditLog = listOf(audit) + s.auditLog))
        return DomainResult.Success(product)
    }

    override fun addCustomer(name: String, phone: String): DomainResult<Customer> {
        if (name.isBlank()) {
            return DomainResult.Error(DomainError.ValidationFailed("اسم العميل مطلوب."))
        }
        val s = _snapshot.value
        val customer = Customer(
            id = idGenerator(),
            name = name.trim(),
            phone = phone.trim(),
            debtBalanceIqd = IqdAmount.ZERO,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "إضافة عميل",
            entityRef = customer.id,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = customer.name,
            createdAtEpochMs = clock(),
        )
        commitState(s.copy(customers = s.customers + customer, auditLog = listOf(audit) + s.auditLog))
        return DomainResult.Success(customer)
    }

    @Synchronized
    override fun recordSale(
        idempotencyKey: String,
        lines: List<SaleLine>,
        payment: SalePaymentBreakdown,
        customerId: String?,
        note: String,
        allowNegativeStockOverride: Boolean,
    ): DomainResult<SaleInvoice> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        if (lines.isEmpty()) {
            return DomainResult.Error(DomainError.ValidationFailed("لا يمكن حفظ فاتورة فارغة."))
        }
        if (allowNegativeStockOverride && !s.currentUser.role.canManagePricing) {
            return DomainResult.Error(DomainError.PermissionDenied("تجاوز المخزون السالب"))
        }

        val productMap = s.products.associateBy { it.id }.toMutableMap()
        val now = clock()
        val totalIqd = lines.fold(IqdAmount.ZERO) { acc, l -> acc + l.lineTotalIqd }

        // Payment balance validation
        val paidEquivalent = payment.iqdReceived +
            s.exchangeRate.usdToIqd(payment.usdReceived) +
            payment.electronicIqd +
            payment.creditIqd -
            payment.iqdChangeGiven
        if (paidEquivalent != totalIqd) {
            return DomainResult.Error(
                DomainError.ValidationFailed("مجموع الدفع (${paidEquivalent.formatArabic()}) لا يطابق إجمالي الفاتورة (${totalIqd.formatArabic()})."),
            )
        }

        val customer = if (payment.creditIqd > IqdAmount.ZERO) {
            val cid = customerId ?: return DomainResult.Error(DomainError.ValidationFailed("يجب تحديد العميل للبيع الآجل."))
            s.customers.firstOrNull { it.id == cid } ?: return DomainResult.Error(DomainError.NotFound("العميل"))
        } else {
            customerId?.let { cid -> s.customers.firstOrNull { it.id == cid } }
        }

        // Validate stock and build normalized lines with current unit cost snapshot
        val invMovements = mutableListOf<InventoryMovement>()
        val normalizedLines = mutableListOf<SaleLine>()
        val invId = idGenerator()
        val invoiceNumber = "INV-${(s.sales.size + 1).toString().padStart(4, '0')}"

        for (line in lines) {
            val prod = productMap[line.productId]
                ?: return DomainResult.Error(DomainError.NotFound("المنتج ${line.productName}"))
            if (line.quantity <= 0L) {
                return DomainResult.Error(DomainError.ValidationFailed("الكمية يجب أن تكون أكبر من صفر."))
            }
            if (!allowNegativeStockOverride && prod.quantityOnHand < line.quantity) {
                return DomainResult.Error(
                    DomainError.InsufficientStock(prod.name, prod.quantityOnHand, line.quantity),
                )
            }
            val newQty = prod.quantityOnHand - line.quantity
            productMap[prod.id] = prod.copy(quantityOnHand = newQty)
            normalizedLines += line.copy(unitCostAtSaleMicros = prod.averageCostMicros)
            invMovements += InventoryMovement(
                id = idGenerator(),
                referenceId = invoiceNumber,
                productId = prod.id,
                productName = prod.name,
                type = InventoryMovementType.SALE_OUT,
                signedQuantity = -line.quantity,
                unitCostMicros = prod.averageCostMicros,
                balanceAfterQuantity = newQty,
                averageCostAfterMicros = prod.averageCostMicros,
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }

        val totalCogs = normalizedLines.fold(IqdAmount.ZERO) { acc, l -> acc + l.lineCogsIqd }

        // Check IQD cash availability when giving change
        val netIqdDelta = payment.iqdReceived - payment.iqdChangeGiven
        if (s.cashboxIqd + netIqdDelta < IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        val cashMovements = mutableListOf<CashMovement>()
        if (payment.iqdReceived > IqdAmount.ZERO) {
            cashMovements += CashMovement(
                id = idGenerator(),
                referenceId = invoiceNumber,
                cashbox = CashboxType.IQD_CASH,
                type = CashMovementType.SALE_CASH_IN,
                signedIqdAmount = payment.iqdReceived,
                exchangeRateSnapshot = s.exchangeRate,
                description = "تحصيل نقدي فاتورة $invoiceNumber",
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }
        if (payment.usdReceived > UsdAmount.ZERO) {
            cashMovements += CashMovement(
                id = idGenerator(),
                referenceId = invoiceNumber,
                cashbox = CashboxType.USD_CASH,
                type = CashMovementType.SALE_CASH_IN,
                signedUsdAmount = payment.usdReceived,
                exchangeRateSnapshot = s.exchangeRate,
                description = "تحصيل دولار فاتورة $invoiceNumber",
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }
        if (payment.iqdChangeGiven > IqdAmount.ZERO) {
            cashMovements += CashMovement(
                id = idGenerator(),
                referenceId = invoiceNumber,
                cashbox = CashboxType.IQD_CASH,
                type = CashMovementType.SALE_CHANGE_OUT,
                signedIqdAmount = -payment.iqdChangeGiven,
                exchangeRateSnapshot = s.exchangeRate,
                description = "إرجاع باقي للزبون فاتورة $invoiceNumber",
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }
        if (payment.electronicIqd > IqdAmount.ZERO) {
            cashMovements += CashMovement(
                id = idGenerator(),
                referenceId = invoiceNumber,
                cashbox = CashboxType.ELECTRONIC,
                type = CashMovementType.SALE_ELECTRONIC_IN,
                signedIqdAmount = payment.electronicIqd,
                exchangeRateSnapshot = s.exchangeRate,
                description = "تحصيل إلكتروني فاتورة $invoiceNumber",
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }

        val updatedCustomers = if (customer != null && payment.creditIqd > IqdAmount.ZERO) {
            s.customers.map {
                if (it.id == customer.id) it.copy(debtBalanceIqd = it.debtBalanceIqd + payment.creditIqd) else it
            }
        } else s.customers

        val newPartyEntries = if (customer != null && payment.creditIqd > IqdAmount.ZERO) {
            listOf(
                PartyLedgerEntry(
                    id = idGenerator(),
                    partyId = customer.id,
                    partyName = customer.name,
                    isSupplier = false,
                    referenceId = invoiceNumber,
                    type = PartyMovementType.CREDIT_SALE,
                    signedAmountIqd = payment.creditIqd,
                    description = "بيع آجل فاتورة $invoiceNumber",
                    createdByUserId = s.currentUser.id,
                    createdAtEpochMs = now,
                ),
            )
        } else emptyList()

        val invoice = SaleInvoice(
            id = invId,
            invoiceNumber = invoiceNumber,
            idempotencyKey = idempotencyKey,
            shiftId = shift.id,
            createdByUserId = s.currentUser.id,
            createdAtEpochMs = now,
            customerId = customer?.id,
            customerName = customer?.name,
            lines = normalizedLines,
            payment = payment,
            exchangeRate = s.exchangeRate,
            totalIqd = totalIqd,
            totalCogsIqd = totalCogs,
            note = note,
        )

        val updatedShift = shift.copy(
            expectedIqd = shift.expectedIqd + netIqdDelta,
            expectedUsd = shift.expectedUsd + payment.usdReceived,
        )

        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "إصدار فاتورة بيع",
            entityRef = invoiceNumber,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${payment.method.titleAr} · ${totalIqd.formatArabic()}",
            createdAtEpochMs = now,
        )

        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd + netIqdDelta,
                cashboxUsd = s.cashboxUsd + payment.usdReceived,
                electronicCollectionIqd = s.electronicCollectionIqd + payment.electronicIqd,
                products = s.products.map { productMap[it.id] ?: it },
                customers = updatedCustomers,
                sales = listOf(invoice) + s.sales,
                cashMovements = cashMovements + s.cashMovements,
                inventoryMovements = invMovements + s.inventoryMovements,
                partyLedger = newPartyEntries + s.partyLedger,
                shifts = s.shifts.map { if (it.id == shift.id) updatedShift else it },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(invoice)
    }

    @Synchronized
    override fun recordPurchase(
        idempotencyKey: String,
        supplierId: String,
        lines: List<PurchaseLine>,
        paidCashIqd: IqdAmount,
        note: String,
    ): DomainResult<PurchaseInvoice> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        val supplier = s.suppliers.firstOrNull { it.id == supplierId }
            ?: return DomainResult.Error(DomainError.NotFound("المورد"))
        if (lines.isEmpty()) {
            return DomainResult.Error(DomainError.ValidationFailed("فاتورة الشراء فارغة."))
        }
        // Explicit domain validation BEFORE computing totals or moving weighted average
        val productMap = s.products.associateBy { it.id }.toMutableMap()
        var totalIqd = IqdAmount.ZERO
        for (line in lines) {
            if (line.quantity <= 0L) {
                return DomainResult.Error(
                    DomainError.ValidationFailed("الكمية المشتراة للمنتج (${line.productName}) يجب أن تكون أكبر من صفر."),
                )
            }
            if (line.unitPurchaseCostIqd < IqdAmount.ZERO) {
                return DomainResult.Error(
                    DomainError.ValidationFailed("تكلفة الشراء للمنتج (${line.productName}) لا يمكن أن تكون سالبة."),
                )
            }
            if (!productMap.containsKey(line.productId)) {
                return DomainResult.Error(DomainError.NotFound("المنتج ${line.productName}"))
            }
            val lineTotal = try {
                line.lineTotalIqd
            } catch (_: ArithmeticException) {
                return DomainResult.Error(DomainError.ValidationFailed("تجاوز رقمي غير صالح في إجمالي السطر (${line.productName})."))
            }
            totalIqd = try {
                totalIqd + lineTotal
            } catch (_: ArithmeticException) {
                return DomainResult.Error(DomainError.ValidationFailed("تجاوز رقمي غير صالح في إجمالي فاتورة الشراء."))
            }
        }
        if (paidCashIqd < IqdAmount.ZERO || paidCashIqd > totalIqd) {
            return DomainResult.Error(DomainError.ValidationFailed("الدفعة النقدية غير صالحة."))
        }
        if (s.cashboxIqd < paidCashIqd) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        val now = clock()
        val invoiceNo = "PUR-${(s.purchases.size + 1).toString().padStart(4, '0')}"
        val creditIqd = totalIqd - paidCashIqd
        val invMovements = mutableListOf<InventoryMovement>()

        for (line in lines) {
            val prod = productMap[line.productId]
                ?: return DomainResult.Error(DomainError.NotFound("المنتج ${line.productName}"))
            val newAvg = AccountingRules.calculateMovingWeightedAverage(
                existingQty = prod.quantityOnHand,
                existingAvgCost = prod.averageCostMicros,
                incomingQty = line.quantity,
                incomingUnitCost = line.unitPurchaseCostIqd,
            )
            val newQty = prod.quantityOnHand + line.quantity
            productMap[prod.id] = prod.copy(quantityOnHand = newQty, averageCostMicros = newAvg)
            invMovements += InventoryMovement(
                id = idGenerator(),
                referenceId = invoiceNo,
                productId = prod.id,
                productName = prod.name,
                type = InventoryMovementType.PURCHASE_IN,
                signedQuantity = line.quantity,
                unitCostMicros = com.example.domain.model.CostMicroIqd.fromWholeIqd(line.unitPurchaseCostIqd),
                balanceAfterQuantity = newQty,
                averageCostAfterMicros = newAvg,
                createdByUserId = s.currentUser.id,
                shiftId = shift.id,
                createdAtEpochMs = now,
            )
        }

        val purchase = PurchaseInvoice(
            id = idGenerator(),
            invoiceNumber = invoiceNo,
            idempotencyKey = idempotencyKey,
            shiftId = shift.id,
            createdByUserId = s.currentUser.id,
            createdAtEpochMs = now,
            supplierId = supplier.id,
            supplierName = supplier.name,
            lines = lines,
            paidCashIqd = paidCashIqd,
            creditIqd = creditIqd,
            totalIqd = totalIqd,
            note = note,
        )

        val newCashMovements = if (paidCashIqd > IqdAmount.ZERO) {
            listOf(
                CashMovement(
                    id = idGenerator(),
                    referenceId = invoiceNo,
                    cashbox = CashboxType.IQD_CASH,
                    type = CashMovementType.PURCHASE_PAYMENT_OUT,
                    signedIqdAmount = -paidCashIqd,
                    exchangeRateSnapshot = s.exchangeRate,
                    description = "دفعة شراء نقدية فاتورة $invoiceNo",
                    createdByUserId = s.currentUser.id,
                    shiftId = shift.id,
                    createdAtEpochMs = now,
                ),
            )
        } else emptyList()

        val newPartyEntries = if (creditIqd > IqdAmount.ZERO) {
            listOf(
                PartyLedgerEntry(
                    id = idGenerator(),
                    partyId = supplier.id,
                    partyName = supplier.name,
                    isSupplier = true,
                    referenceId = invoiceNo,
                    type = PartyMovementType.CREDIT_PURCHASE,
                    signedAmountIqd = creditIqd,
                    description = "شراء آجل فاتورة $invoiceNo",
                    createdByUserId = s.currentUser.id,
                    createdAtEpochMs = now,
                ),
            )
        } else emptyList()

        val updatedSuppliers = s.suppliers.map {
            if (it.id == supplier.id) it.copy(payableBalanceIqd = it.payableBalanceIqd + creditIqd) else it
        }
        val updatedShift = shift.copy(expectedIqd = shift.expectedIqd - paidCashIqd)

        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "تسجيل فاتورة شراء",
            entityRef = invoiceNo,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${supplier.name} · ${totalIqd.formatArabic()}",
            createdAtEpochMs = now,
        )

        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd - paidCashIqd,
                products = s.products.map { productMap[it.id] ?: it },
                suppliers = updatedSuppliers,
                purchases = listOf(purchase) + s.purchases,
                cashMovements = newCashMovements + s.cashMovements,
                inventoryMovements = invMovements + s.inventoryMovements,
                partyLedger = newPartyEntries + s.partyLedger,
                shifts = s.shifts.map { if (it.id == shift.id) updatedShift else it },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(purchase)
    }

    @Synchronized
    override fun paySupplier(
        idempotencyKey: String,
        supplierId: String,
        amountIqd: IqdAmount,
        note: String,
    ): DomainResult<PartyLedgerEntry> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        val supplier = s.suppliers.firstOrNull { it.id == supplierId }
            ?: return DomainResult.Error(DomainError.NotFound("المورد"))
        if (amountIqd <= IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("مبلغ السداد يجب أن يكون أكبر من صفر."))
        }
        if (amountIqd > supplier.payableBalanceIqd) {
            return DomainResult.Error(
                DomainError.ValidationFailed("المبلغ يتجاوز المستحق الحالي للمورد (${supplier.payableBalanceIqd.formatArabic()})."),
            )
        }
        if (s.cashboxIqd < amountIqd) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        val now = clock()
        val ref = "SPAY-${(s.partyLedger.size + 1).toString().padStart(4, '0')}"
        val entry = PartyLedgerEntry(
            id = idGenerator(),
            partyId = supplier.id,
            partyName = supplier.name,
            isSupplier = true,
            referenceId = ref,
            type = PartyMovementType.SUPPLIER_PAYMENT,
            signedAmountIqd = -amountIqd,
            description = note.ifBlank { "سداد نقدي للمورد ${supplier.name}" },
            createdByUserId = s.currentUser.id,
            createdAtEpochMs = now,
        )
        val cm = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.SUPPLIER_PAYMENT_OUT,
            signedIqdAmount = -amountIqd,
            exchangeRateSnapshot = s.exchangeRate,
            description = entry.description,
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "سداد مورد",
            entityRef = ref,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${supplier.name} · ${amountIqd.formatArabic()}",
            createdAtEpochMs = now,
        )
        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd - amountIqd,
                suppliers = s.suppliers.map {
                    if (it.id == supplier.id) it.copy(payableBalanceIqd = it.payableBalanceIqd - amountIqd) else it
                },
                cashMovements = listOf(cm) + s.cashMovements,
                partyLedger = listOf(entry) + s.partyLedger,
                shifts = s.shifts.map {
                    if (it.id == shift.id) it.copy(expectedIqd = it.expectedIqd - amountIqd) else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(entry)
    }

    @Synchronized
    override fun collectDebt(
        idempotencyKey: String,
        customerId: String,
        amountIqd: IqdAmount,
        note: String,
    ): DomainResult<PartyLedgerEntry> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        val customer = s.customers.firstOrNull { it.id == customerId }
            ?: return DomainResult.Error(DomainError.NotFound("العميل"))
        if (amountIqd <= IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("مبلغ التحصيل يجب أن يكون أكبر من صفر."))
        }
        if (amountIqd > customer.debtBalanceIqd) {
            return DomainResult.Error(DomainError.ValidationFailed("المبلغ يتجاوز دين العميل الحالي (${customer.debtBalanceIqd.formatArabic()})."))
        }

        val now = clock()
        val ref = "COL-${(s.partyLedger.size + 1).toString().padStart(4, '0')}"
        val entry = PartyLedgerEntry(
            id = idGenerator(),
            partyId = customer.id,
            partyName = customer.name,
            isSupplier = false,
            referenceId = ref,
            type = PartyMovementType.COLLECTION,
            signedAmountIqd = -amountIqd,
            description = note.ifBlank { "تحصيل دين نقدي من ${customer.name}" },
            createdByUserId = s.currentUser.id,
            createdAtEpochMs = now,
        )
        val cm = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.DEBT_COLLECTION_IN,
            signedIqdAmount = amountIqd,
            exchangeRateSnapshot = s.exchangeRate,
            description = entry.description,
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "تحصيل دين (ليس مبيعة)",
            entityRef = ref,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${customer.name} · ${amountIqd.formatArabic()}",
            createdAtEpochMs = now,
        )
        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd + amountIqd,
                customers = s.customers.map {
                    if (it.id == customer.id) it.copy(debtBalanceIqd = it.debtBalanceIqd - amountIqd) else it
                },
                cashMovements = listOf(cm) + s.cashMovements,
                partyLedger = listOf(entry) + s.partyLedger,
                shifts = s.shifts.map {
                    if (it.id == shift.id) it.copy(expectedIqd = it.expectedIqd + amountIqd) else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(entry)
    }

    @Synchronized
    override fun recordReturn(
        idempotencyKey: String,
        originalInvoiceId: String,
        lines: List<ReturnLine>,
        refundCashIqd: IqdAmount,
        refundCreditAdjustmentIqd: IqdAmount,
        reason: String,
    ): DomainResult<ReturnRecord> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        val original = s.sales.firstOrNull { it.id == originalInvoiceId }
            ?: return DomainResult.Error(DomainError.NotFound("الفاتورة الأصلية"))
        if (lines.isEmpty()) {
            return DomainResult.Error(DomainError.InvalidReturn("يجب اختيار صنف واحد على الأقل."))
        }
        if (refundCashIqd < IqdAmount.ZERO || refundCreditAdjustmentIqd < IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.InvalidReturn("مبالغ رد المرتجع لا يمكن أن تكون سالبة."))
        }
        if (refundCreditAdjustmentIqd > IqdAmount.ZERO) {
            val customerId = original.customerId
                ?: return DomainResult.Error(
                    DomainError.InvalidReturn("لا يمكن إجراء تسوية ائتمانية لفاتورة غير مرتبطة بعميل."),
                )
            val customer = s.customers.firstOrNull { it.id == customerId }
                ?: return DomainResult.Error(DomainError.NotFound("العميل"))
            if (refundCreditAdjustmentIqd > customer.debtBalanceIqd) {
                return DomainResult.Error(
                    DomainError.InvalidReturn(
                        "التسوية الائتمانية (${refundCreditAdjustmentIqd.formatArabic()}) تتجاوز دين العميل الحالي (${customer.debtBalanceIqd.formatArabic()}).",
                    ),
                )
            }
        }

        val totalRefund = lines.fold(IqdAmount.ZERO) { acc, l -> acc + l.refundTotalIqd }
        if (refundCashIqd + refundCreditAdjustmentIqd != totalRefund) {
            return DomainResult.Error(DomainError.InvalidReturn("توزيع رد المبلغ لا يطابق قيمة المرتجع."))
        }
        if (s.cashboxIqd < refundCashIqd) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        // Validate quantities against original invoice minus prior returns
        val alreadyReturned = s.returns
            .filter { it.originalInvoiceId == original.id }
            .flatMap { it.lines }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.quantity } }

        val origByProd = original.lines.associateBy { it.productId }
        val productMap = s.products.associateBy { it.id }.toMutableMap()
        val now = clock()
        val returnNo = "RET-${(s.returns.size + 1).toString().padStart(4, '0')}"
        val invMovements = mutableListOf<InventoryMovement>()
        val normalizedLines = mutableListOf<ReturnLine>()

        for (line in lines) {
            val origLine = origByProd[line.productId]
                ?: return DomainResult.Error(DomainError.InvalidReturn("الصنف ${line.productName} غير موجود في الفاتورة الأصلية."))
            val maxReturnable = origLine.quantity - (alreadyReturned[line.productId] ?: 0L)
            if (line.quantity <= 0L || line.quantity > maxReturnable) {
                return DomainResult.Error(
                    DomainError.InvalidReturn("الكمية المرتجعة لـ ${line.productName} تتجاوز المتاح للإرجاع ($maxReturnable)."),
                )
            }
            val fixedLine = line.copy(
                unitSalePriceIqd = origLine.unitSalePriceIqd,
                unitCostAtOriginalSaleMicros = origLine.unitCostAtSaleMicros,
            )
            normalizedLines += fixedLine

            if (fixedLine.isResellable) {
                val prod = productMap[fixedLine.productId]
                    ?: return DomainResult.Error(DomainError.NotFound("المنتج ${fixedLine.productName}"))
                val newAvg = AccountingRules.calculateAverageCostAfterResellableReturn(
                    currentQty = prod.quantityOnHand,
                    currentAvgCost = prod.averageCostMicros,
                    returnedQty = fixedLine.quantity,
                    originalSaleUnitCost = origLine.unitCostAtSaleMicros,
                )
                val newQty = prod.quantityOnHand + fixedLine.quantity
                productMap[prod.id] = prod.copy(quantityOnHand = newQty, averageCostMicros = newAvg)
                invMovements += InventoryMovement(
                    id = idGenerator(),
                    referenceId = returnNo,
                    productId = prod.id,
                    productName = prod.name,
                    type = InventoryMovementType.RETURN_IN,
                    signedQuantity = fixedLine.quantity,
                    unitCostMicros = origLine.unitCostAtSaleMicros,
                    balanceAfterQuantity = newQty,
                    averageCostAfterMicros = newAvg,
                    createdByUserId = s.currentUser.id,
                    shiftId = shift.id,
                    createdAtEpochMs = now,
                )
            }
        }

        val totalCogsReversal = normalizedLines.fold(IqdAmount.ZERO) { acc, l -> acc + l.cogsReversalIqd }
        val record = ReturnRecord(
            id = idGenerator(),
            returnNumber = returnNo,
            originalInvoiceId = original.id,
            originalInvoiceNumber = original.invoiceNumber,
            idempotencyKey = idempotencyKey,
            shiftId = shift.id,
            createdByUserId = s.currentUser.id,
            createdAtEpochMs = now,
            lines = normalizedLines,
            refundCashIqd = refundCashIqd,
            refundCreditAdjustmentIqd = refundCreditAdjustmentIqd,
            totalRefundIqd = totalRefund,
            totalCogsReversalIqd = totalCogsReversal,
            reason = reason,
        )

        val newCashMovements = if (refundCashIqd > IqdAmount.ZERO) {
            listOf(
                CashMovement(
                    id = idGenerator(),
                    referenceId = returnNo,
                    cashbox = CashboxType.IQD_CASH,
                    type = CashMovementType.RETURN_REFUND_OUT,
                    signedIqdAmount = -refundCashIqd,
                    exchangeRateSnapshot = s.exchangeRate,
                    description = "رد نقدي مرتجع $returnNo من ${original.invoiceNumber}",
                    createdByUserId = s.currentUser.id,
                    shiftId = shift.id,
                    createdAtEpochMs = now,
                ),
            )
        } else emptyList()

        val updatedCustomers = if (original.customerId != null && refundCreditAdjustmentIqd > IqdAmount.ZERO) {
            s.customers.map {
                if (it.id == original.customerId) {
                    it.copy(debtBalanceIqd = it.debtBalanceIqd - refundCreditAdjustmentIqd)
                } else it
            }
        } else s.customers

        val newPartyEntries = if (original.customerId != null && refundCreditAdjustmentIqd > IqdAmount.ZERO) {
            listOf(
                PartyLedgerEntry(
                    id = idGenerator(),
                    partyId = original.customerId,
                    partyName = original.customerName.orEmpty(),
                    isSupplier = false,
                    referenceId = returnNo,
                    type = PartyMovementType.RETURN_CREDIT,
                    signedAmountIqd = -refundCreditAdjustmentIqd,
                    description = "تخفيض دين بمرتجع $returnNo",
                    createdByUserId = s.currentUser.id,
                    createdAtEpochMs = now,
                ),
            )
        } else emptyList()

        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "حركة مرتجع موثقة",
            entityRef = returnNo,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "مرجع ${original.invoiceNumber} · ${totalRefund.formatArabic()}",
            createdAtEpochMs = now,
        )

        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd - refundCashIqd,
                products = s.products.map { productMap[it.id] ?: it },
                customers = updatedCustomers,
                returns = listOf(record) + s.returns,
                cashMovements = newCashMovements + s.cashMovements,
                inventoryMovements = invMovements + s.inventoryMovements,
                partyLedger = newPartyEntries + s.partyLedger,
                shifts = s.shifts.map {
                    if (it.id == shift.id) it.copy(expectedIqd = it.expectedIqd - refundCashIqd) else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(record)
    }

    @Synchronized
    override fun recordOperatingExpense(
        idempotencyKey: String,
        amountIqd: IqdAmount,
        description: String,
    ): DomainResult<CashMovement> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        if (amountIqd <= IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("مبلغ المصروف يجب أن يكون أكبر من صفر."))
        }
        if (s.cashboxIqd < amountIqd) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        val now = clock()
        val ref = "EXP-${(s.cashMovements.size + 1).toString().padStart(4, '0')}"
        val cm = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.OPERATING_EXPENSE,
            signedIqdAmount = -amountIqd,
            exchangeRateSnapshot = s.exchangeRate,
            description = description.ifBlank { "مصروف تشغيلي" },
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "مصروف تشغيلي",
            entityRef = ref,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${cm.description} · ${amountIqd.formatArabic()}",
            createdAtEpochMs = now,
        )
        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd - amountIqd,
                cashMovements = listOf(cm) + s.cashMovements,
                shifts = s.shifts.map {
                    if (it.id == shift.id) it.copy(expectedIqd = it.expectedIqd - amountIqd) else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(cm)
    }

    @Synchronized
    override fun recordOwnerWithdrawal(
        idempotencyKey: String,
        amountIqd: IqdAmount,
        description: String,
    ): DomainResult<CashMovement> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        if (!s.currentUser.role.canWithdrawAsOwner) {
            return DomainResult.Error(DomainError.PermissionDenied("سحب المالك"))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        if (amountIqd <= IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("مبلغ السحب يجب أن يكون أكبر من صفر."))
        }
        if (s.cashboxIqd < amountIqd) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.IQD_CASH.titleAr))
        }

        val now = clock()
        val ref = "DRW-${(s.cashMovements.size + 1).toString().padStart(4, '0')}"
        val cm = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.OWNER_WITHDRAWAL,
            signedIqdAmount = -amountIqd,
            exchangeRateSnapshot = s.exchangeRate,
            description = description.ifBlank { "سحب المالك (لا يُحتسب مصروفاً)" },
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "سحب المالك",
            entityRef = ref,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${amountIqd.formatArabic()} (حركة حقوق ملكية وليست مصروفاً)",
            createdAtEpochMs = now,
        )
        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd - amountIqd,
                cashMovements = listOf(cm) + s.cashMovements,
                shifts = s.shifts.map {
                    if (it.id == shift.id) it.copy(expectedIqd = it.expectedIqd - amountIqd) else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(cm)
    }

    @Synchronized
    override fun exchangeUsdToIqd(
        idempotencyKey: String,
        usdAmount: UsdAmount,
        rateOverride: ExchangeRate?,
        description: String,
    ): DomainResult<Pair<CashMovement, CashMovement>> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        if (usdAmount <= UsdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("مبلغ التصريف يجب أن يكون أكبر من صفر."))
        }
        if (s.cashboxUsd < usdAmount) {
            return DomainResult.Error(DomainError.InsufficientCashbox(CashboxType.USD_CASH.titleAr))
        }

        val rate = rateOverride ?: s.exchangeRate
        val iqdOut = rate.usdToIqd(usdAmount)
        val now = clock()
        val ref = "FX-${(s.cashMovements.size + 1).toString().padStart(4, '0')}"

        val usdOutMove = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.USD_CASH,
            type = CashMovementType.FX_EXCHANGE_OUT,
            signedUsdAmount = -usdAmount,
            exchangeRateSnapshot = rate,
            description = description.ifBlank { "تصريف عملات صادر (${usdAmount.formatUsd()})" },
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val iqdInMove = CashMovement(
            id = idGenerator(),
            referenceId = ref,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.FX_EXCHANGE_IN,
            signedIqdAmount = iqdOut,
            exchangeRateSnapshot = rate,
            description = description.ifBlank { "تصريف عملات وارد (${iqdOut.formatArabic()})" },
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = now,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "تصريف عملات (ليس مبيعة)",
            entityRef = ref,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "${usdAmount.formatUsd()} → ${iqdOut.formatArabic()} بسعر ${rate.formatArabic()}",
            createdAtEpochMs = now,
        )
        commitState(
            s.copy(
                cashboxUsd = s.cashboxUsd - usdAmount,
                cashboxIqd = s.cashboxIqd + iqdOut,
                cashMovements = listOf(iqdInMove, usdOutMove) + s.cashMovements,
                shifts = s.shifts.map {
                    if (it.id == shift.id) {
                        it.copy(expectedUsd = it.expectedUsd - usdAmount, expectedIqd = it.expectedIqd + iqdOut)
                    } else it
                },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(usdOutMove to iqdInMove)
    }

    @Synchronized
    override fun openShift(
        idempotencyKey: String,
        openingIqd: IqdAmount,
        openingUsd: UsdAmount,
    ): DomainResult<ShiftRecord> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        if (s.activeShift != null) {
            return DomainResult.Error(DomainError.ValidationFailed("توجد وردية مفتوحة بالفعل؛ أغلقها أولاً."))
        }
        val shift = ShiftRecord(
            id = idGenerator(),
            shiftNumber = "SH-${(s.shifts.size + 1).toString().padStart(3, '0')}",
            responsibleUserId = s.currentUser.id,
            responsibleUserName = s.currentUser.displayName,
            status = ShiftStatus.OPEN,
            openedAtEpochMs = clock(),
            openingIqd = openingIqd,
            openingUsd = openingUsd,
            expectedIqd = openingIqd,
            expectedUsd = openingUsd,
        )
        commitState(
            s.copy(
                shifts = listOf(shift) + s.shifts,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(shift)
    }

    @Synchronized
    override fun closeShift(
        idempotencyKey: String,
        countedIqd: IqdAmount,
        countedUsd: UsdAmount,
    ): DomainResult<ShiftRecord> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        val shift = s.activeShift ?: return DomainResult.Error(DomainError.NoOpenShift())
        val closed = shift.copy(
            status = ShiftStatus.CLOSED,
            closedAtEpochMs = clock(),
            countedIqd = countedIqd,
            countedUsd = countedUsd,
        )
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "إغلاق وردية",
            entityRef = shift.shiftNumber,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "المتوقع ${shift.expectedIqd.formatArabic()} | المعدود ${countedIqd.formatArabic()} | الفرق ${(countedIqd - shift.expectedIqd).formatArabic()}",
            createdAtEpochMs = clock(),
        )
        commitState(
            s.copy(
                shifts = s.shifts.map { if (it.id == shift.id) closed else it },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(closed)
    }

    @Synchronized
    override fun approveShiftShortageAsLoss(
        idempotencyKey: String,
        shiftId: String,
    ): DomainResult<ShiftRecord> {
        val s = _snapshot.value
        if (idempotencyKey in s.processedIdempotencyKeys) {
            return DomainResult.Error(DomainError.DuplicateOperation(idempotencyKey))
        }
        if (!s.currentUser.role.canApproveShortage) {
            return DomainResult.Error(DomainError.PermissionDenied("اعتماد عجز الصندوق كخسارة"))
        }
        val shift = s.shifts.firstOrNull { it.id == shiftId }
            ?: return DomainResult.Error(DomainError.NotFound("الوردية"))
        if (shift.status != ShiftStatus.CLOSED || shift.shortageApprovedAsLoss) {
            return DomainResult.Error(DomainError.ValidationFailed("الوردية مفتوحة أو تم اعتماد فرقها مسبقاً."))
        }
        val variance = shift.iqdVariance ?: return DomainResult.Error(DomainError.ValidationFailed("لا يوجد عدّ فعلي للوردية."))
        if (variance >= IqdAmount.ZERO) {
            return DomainResult.Error(DomainError.ValidationFailed("لا يوجد عجز لاعتماده كخسارة."))
        }

        val shortageMove = CashMovement(
            id = idGenerator(),
            referenceId = shift.shiftNumber,
            cashbox = CashboxType.IQD_CASH,
            type = CashMovementType.SHIFT_SHORTAGE_APPROVED,
            signedIqdAmount = variance,
            exchangeRateSnapshot = s.exchangeRate,
            description = "اعتماد عجز الوردية ${shift.shiftNumber} كخسارة مستقلة",
            createdByUserId = s.currentUser.id,
            shiftId = shift.id,
            createdAtEpochMs = clock(),
        )
        val approvedShift = shift.copy(shortageApprovedAsLoss = true)
        val audit = AuditEntry(
            id = idGenerator(),
            actionTitle = "اعتماد عجز صندوق كخسارة",
            entityRef = shift.shiftNumber,
            actorName = s.currentUser.displayName,
            actorRole = s.currentUser.role,
            details = "اعتماد ${variance.formatArabic()} بصورة مستقلة بعد المراجعة.",
            createdAtEpochMs = clock(),
        )
        commitState(
            s.copy(
                cashboxIqd = s.cashboxIqd + variance,
                cashMovements = listOf(shortageMove) + s.cashMovements,
                shifts = s.shifts.map { if (it.id == shift.id) approvedShift else it },
                auditLog = listOf(audit) + s.auditLog,
                processedIdempotencyKeys = s.processedIdempotencyKeys + idempotencyKey,
            ),
        )
        return DomainResult.Success(approvedShift)
    }
}
