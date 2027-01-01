package com.example.data.adapters

import com.example.domain.model.DomainResult
import com.example.domain.model.SaleInvoice
import com.example.domain.repository.BackupServicePort
import com.example.domain.repository.BarcodeScannerPort
import com.example.domain.repository.CashDrawerPort
import com.example.domain.repository.IntegrationMode
import com.example.domain.repository.PortStatus
import com.example.domain.repository.ReceiptPrinterPort

/**
 * Simulated infrastructure and hardware adapters for Phase 1.
 * Production replacements (`EscPosPrinter`, `UsbHidBarcodeScanner`, `EncryptedSqliteBackup`)
 * drop in through `AppContainer` without modifying UI or domain layers.
 */

class SimulatedReceiptPrinter : ReceiptPrinterPort {
    override val status: PortStatus = PortStatus(
        portName = "ReceiptPrinterPort",
        titleAr = "الطابعة الحرارية (58/80mm)",
        mode = IntegrationMode.SIMULATED,
        detailAr = "معاينة إيصال رقمي فقط حالياً · جاهزة لاستبدالها بـ ESC/POS Bitmap RTL لاحقاً.",
    )

    override fun printInvoice(invoice: SaleInvoice, paperWidthMm: Int): DomainResult<String> =
        DomainResult.Success("محاكاة طباعة الفاتورة ${invoice.invoiceNumber} ($paperWidthMm ملم).")
}

class SimulatedBarcodeScanner : BarcodeScannerPort {
    override val status: PortStatus = PortStatus(
        portName = "BarcodeScannerPort",
        titleAr = "قارئ الباركود (HID)",
        mode = IntegrationMode.SIMULATED,
        detailAr = "مسح تجريبي وإدخال يدوي حالياً · جاهز لربط قارئ USB/BT HID.",
    )

    override fun simulateScan(barcode: String): DomainResult<String> =
        DomainResult.Success(barcode.trim())
}

class SimulatedCashDrawer : CashDrawerPort {
    override val status: PortStatus = PortStatus(
        portName = "CashDrawerPort",
        titleAr = "درج النقود (RJ11)",
        mode = IntegrationMode.SIMULATED,
        detailAr = "مؤشر بصري فقط حالياً · جاهز لإرسال نبضة ESC p خلف الطابعة.",
    )

    override fun openDrawer(reason: String): DomainResult<String> =
        DomainResult.Success("محاكاة فتح درج النقود: $reason")
}

class SimulatedBackupService : BackupServicePort {
    private var lastLabel = "لم تُنفَّذ نسخة إنتاجية بعد (محاكاة المرحلة 1)"

    override val status: PortStatus = PortStatus(
        portName = "BackupServicePort",
        titleAr = "النسخ الاحتياطي والاستعادة",
        mode = IntegrationMode.SIMULATED,
        detailAr = "واجهة جاهزة لاستبدالها بنسخ SQLite Online Backup مشفّر مع Checksum.",
    )

    override fun lastSuccessfulBackupLabel(): String = lastLabel

    override fun createBackup(): DomainResult<String> {
        lastLabel = "تم إنشاء لقطة عرض محاكاة بنجاح"
        return DomainResult.Success(lastLabel)
    }
}
