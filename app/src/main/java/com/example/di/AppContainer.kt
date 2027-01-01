package com.example.di

import android.content.Context
import com.example.data.adapters.SimulatedBackupService
import com.example.data.adapters.SimulatedBarcodeScanner
import com.example.data.adapters.SimulatedCashDrawer
import com.example.data.adapters.SimulatedReceiptPrinter
import com.example.data.demo.DemoMarketsStore
import com.example.data.storage.LocalFileSnapshotStorage
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.AuthServicePort
import com.example.domain.repository.BackupServicePort
import com.example.domain.repository.BarcodeScannerPort
import com.example.domain.repository.CashDrawerPort
import com.example.domain.repository.CashboxRepository
import com.example.domain.repository.CustomersRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PortStatus
import com.example.domain.repository.PurchasesRepository
import com.example.domain.repository.ReceiptPrinterPort
import com.example.domain.repository.ReportsRepository
import com.example.domain.repository.ReturnsRepository
import com.example.domain.repository.SalesRepository
import com.example.domain.repository.ShiftsRepository
import com.example.domain.repository.SnapshotStoragePort
import com.example.domain.repository.StoreStateRepository
import java.io.File

/**
 * Manual dependency container (Constructor Injection) for Markets OS.
 *
 * Intentionally avoids annotation-processor DI overhead so future Android developers can
 * inspect and swap production implementations in one single place.
 */
class AppContainer(
    snapshotStorage: SnapshotStoragePort? = null,
) {
    constructor(context: Context) : this(
        snapshotStorage = LocalFileSnapshotStorage(File(context.applicationContext.filesDir, "markets_os_snapshots")),
    )

    private val demoStore = DemoMarketsStore(snapshotStorage = snapshotStorage)

    // Swappable repositories
    val storeStateRepository: StoreStateRepository = demoStore
    val salesRepository: SalesRepository = demoStore
    val inventoryRepository: InventoryRepository = demoStore
    val purchasesRepository: PurchasesRepository = demoStore
    val customersRepository: CustomersRepository = demoStore
    val returnsRepository: ReturnsRepository = demoStore
    val cashboxRepository: CashboxRepository = demoStore
    val shiftsRepository: ShiftsRepository = demoStore
    val reportsRepository: ReportsRepository = demoStore
    val auditRepository: AuditRepository = demoStore
    val authService: AuthServicePort = demoStore

    // Swappable hardware / infrastructure ports
    val receiptPrinter: ReceiptPrinterPort = SimulatedReceiptPrinter()
    val barcodeScanner: BarcodeScannerPort = SimulatedBarcodeScanner()
    val cashDrawer: CashDrawerPort = SimulatedCashDrawer()
    val backupService: BackupServicePort = SimulatedBackupService()

    val portStatuses: List<PortStatus> = listOf(
        receiptPrinter.status,
        barcodeScanner.status,
        cashDrawer.status,
        backupService.status,
    )
}
