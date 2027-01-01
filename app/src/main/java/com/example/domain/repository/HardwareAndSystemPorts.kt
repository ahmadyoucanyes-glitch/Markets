package com.example.domain.repository

import com.example.domain.model.DomainResult
import com.example.domain.model.SaleInvoice

/**
 * Hardware and infrastructure ports isolating Android/device integrations from shared domain logic.
 *
 * Phase 1 uses simulated adapters in `data/adapters/SimulatedPorts.kt`.
 * Production phases swap in real ESC/POS printing, USB/BT barcode HID, RJ11 cash drawer pulse,
 * and encrypted SQLite backup adapters without changing ViewModels or Compose screens.
 */

enum class IntegrationMode(val labelAr: String) {
    SIMULATED("محاكاة · المرحلة 1"),
    PRODUCTION_READY("عقد جاهز للإنتاج"),
}

data class PortStatus(
    val portName: String,
    val titleAr: String,
    val mode: IntegrationMode,
    val detailAr: String,
)

interface ReceiptPrinterPort {
    val status: PortStatus
    fun printInvoice(invoice: SaleInvoice, paperWidthMm: Int = 80): DomainResult<String>
}

interface BarcodeScannerPort {
    val status: PortStatus
    fun simulateScan(barcode: String): DomainResult<String>
}

interface CashDrawerPort {
    val status: PortStatus
    fun openDrawer(reason: String): DomainResult<String>
}

interface BackupServicePort {
    val status: PortStatus
    fun lastSuccessfulBackupLabel(): String
    fun createBackup(): DomainResult<String>
}

interface SnapshotStoragePort {
    fun saveJson(key: String, payload: String)
    fun loadJson(key: String): String?
    fun clear(key: String)
}
