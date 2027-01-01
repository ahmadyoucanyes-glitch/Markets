package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppRoutes
import com.example.ui.state.MarketsUiState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MarketsTheme

/**
 * Displays REAL live data from the central DemoMarketsStore for modules scheduled for interactive
 * forms in Phase 2 & Phase 3, keeping Phase 1 honest, functional, and free of placeholder fluff.
 */
@Composable
fun ModuleWorkspaceScreen(
    route: String,
    uiState: MarketsUiState,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    val semantic = MarketsTheme.semantic

    val phaseBadge = when (route) {
        AppRoutes.POS, AppRoutes.INVENTORY, AppRoutes.PURCHASES -> "واجهة الإدخال الكاملة: المرحلة 2"
        else -> "واجهة الإدخال الكاملة: المرحلة 3"
    }
    val heading = when (route) {
        AppRoutes.POS -> "نقطة البيع (POS) وسجل الفواتير"
        AppRoutes.INVENTORY -> "المنتجات وتقييم المخزون"
        AppRoutes.FINANCE -> "الصناديق والعملات والمصروفات"
        AppRoutes.REPORTS -> "التقارير السبعة (معاينة حية)"
        AppRoutes.PURCHASES -> "المشتريات والموردون"
        AppRoutes.CUSTOMERS -> "العملاء والديون والتحصيلات"
        AppRoutes.RETURNS -> "المرتجعات المبسطة"
        AppRoutes.SHIFTS -> "الورديات والإغلاق"
        else -> "عرض القسم"
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        StatusPill(
                            text = phaseBadge,
                            color = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "طبقة النواة والعقود (Domain & Repositories) جاهزة وتعمل الآن؛ أدناه البيانات الفعلية المباشرة من المخزن المركزي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            when (route) {
                AppRoutes.POS -> {
                    item {
                        SectionHeader(title = "الفواتير المسجّلة (${snapshot.sales.size})")
                    }
                    if (snapshot.sales.isEmpty()) {
                        item { EmptyHintCard("لا توجد فواتير بعد. شغّل «سيناريو اليوم الكامل» من الرئيسية لمشاهدة الفواتير الفعلية هنا.") }
                    } else {
                        items(snapshot.sales, key = { it.id }) { sale ->
                            DataRowCard(
                                title = "${sale.invoiceNumber} · ${sale.payment.method.titleAr}",
                                subtitle = "${sale.lines.size} أصناف${sale.customerName?.let { " · $it" } ?: ""} · ${sale.note}",
                                value = sale.totalIqd.formatArabic(),
                                meta = "COGS: ${sale.totalCogsIqd.formatArabic()}",
                            )
                        }
                    }
                }

                AppRoutes.INVENTORY -> {
                    item {
                        SectionHeader(
                            title = "الأصناف (${snapshot.products.size})",
                            subtitle = "إجمالي قيمة المخزون: ${snapshot.totalInventoryValueIqd.formatArabic()}",
                        )
                    }
                    items(snapshot.products, key = { it.id }) { product ->
                        DataRowCard(
                            title = "${product.name} (${product.quantityOnHand} ${product.unitLabel})",
                            subtitle = "متوسط التكلفة: ${product.averageCostMicros.formatArabic()} · بيع: ${product.salePriceIqd.formatArabic()}",
                            value = product.inventoryValueIqd.formatArabic(),
                            meta = product.barcode ?: "بدون باركود",
                            monoMeta = true,
                        )
                    }
                }

                AppRoutes.PURCHASES -> {
                    item { SectionHeader(title = "الموردون (${snapshot.suppliers.size})") }
                    items(snapshot.suppliers, key = { it.id }) { supplier ->
                        DataRowCard(
                            title = supplier.name,
                            subtitle = supplier.phone,
                            value = supplier.payableBalanceIqd.formatArabic(),
                            meta = "مستحق للمورد",
                        )
                    }
                    item { SectionHeader(title = "فواتير المشتريات (${snapshot.purchases.size})") }
                    if (snapshot.purchases.isEmpty()) {
                        item { EmptyHintCard("لا توجد مشتريات بعد. شغّل سيناريو اليوم الكامل لمشاهدة تحديث المتوسط المرجح.") }
                    } else {
                        items(snapshot.purchases, key = { it.id }) { pur ->
                            DataRowCard(
                                title = "${pur.invoiceNumber} · ${pur.supplierName}",
                                subtitle = pur.note,
                                value = pur.totalIqd.formatArabic(),
                                meta = "آجل: ${pur.creditIqd.formatArabic()}",
                            )
                        }
                    }
                }

                AppRoutes.CUSTOMERS -> {
                    item { SectionHeader(title = "العملاء (${snapshot.customers.size})") }
                    items(snapshot.customers, key = { it.id }) { customer ->
                        DataRowCard(
                            title = customer.name,
                            subtitle = customer.phone,
                            value = customer.debtBalanceIqd.formatArabic(),
                            meta = "رصيد الدين الحالي",
                        )
                    }
                }

                AppRoutes.RETURNS -> {
                    item { SectionHeader(title = "المرتجعات الموثقة (${snapshot.returns.size})") }
                    if (snapshot.returns.isEmpty()) {
                        item { EmptyHintCard("لا توجد مرتجعات بعد. شغّل سيناريو اليوم الكامل لمشاهدة المرتجع المرتبط بالفاتورة الأولى.") }
                    } else {
                        items(snapshot.returns, key = { it.id }) { ret ->
                            DataRowCard(
                                title = "${ret.returnNumber} ← ${ret.originalInvoiceNumber}",
                                subtitle = ret.reason,
                                value = ret.totalRefundIqd.formatArabic(),
                                meta = "عكس COGS: ${ret.totalCogsReversalIqd.formatArabic()}",
                            )
                        }
                    }
                }

                AppRoutes.FINANCE -> {
                    item {
                        SectionHeader(title = "أرصدة الصناديق الحالية")
                    }
                    item {
                        DataRowCard(
                            title = "صندوق الدينار العراقي",
                            subtitle = "يشمل المبيعات النقدية، التحصيلات، المصروفات، والسحوبات",
                            value = snapshot.cashboxIqd.formatArabic(),
                            meta = "سحب المالك: ${snapshot.ownerWithdrawalsIqd.formatArabic()}",
                        )
                    }
                    item {
                        DataRowCard(
                            title = "صندوق الدولار الأمريكي",
                            subtitle = "سعر الصرف المرجعي: ${snapshot.exchangeRate.formatArabic()}",
                            value = snapshot.cashboxUsd.formatUsd(),
                            meta = "المكافئ: ${snapshot.exchangeRate.usdToIqd(snapshot.cashboxUsd).formatArabic()}",
                        )
                    }
                    item {
                        DataRowCard(
                            title = "التحصيل الإلكتروني",
                            subtitle = "مبيعات المحافظ والبطاقات",
                            value = snapshot.electronicCollectionIqd.formatArabic(),
                            meta = "مستقل عن الصناديق النقدية",
                        )
                    }
                    item { SectionHeader(title = "سجل حركات الصندوق (${snapshot.cashMovements.size})") }
                    items(snapshot.cashMovements.take(15), key = { it.id }) { cm ->
                        val amt = if (cm.signedUsdAmount.cents != 0L) cm.signedUsdAmount.formatUsd() else cm.signedIqdAmount.formatArabic()
                        DataRowCard(
                            title = "${cm.type.titleAr} · ${cm.referenceId}",
                            subtitle = cm.description,
                            value = amt,
                            meta = cm.cashbox.titleAr,
                        )
                    }
                }

                AppRoutes.SHIFTS -> {
                    item { SectionHeader(title = "الورديات (${snapshot.shifts.size})") }
                    items(snapshot.shifts, key = { it.id }) { shift ->
                        val variance = shift.iqdVariance?.formatArabic() ?: "قيد العمل"
                        DataRowCard(
                            title = "${shift.shiftNumber} · ${shift.status.titleAr}",
                            subtitle = "المسؤول: ${shift.responsibleUserName} · المتوقع: ${shift.expectedIqd.formatArabic()} / ${shift.expectedUsd.formatUsd()}",
                            value = variance,
                            meta = if (shift.shortageApprovedAsLoss) "العجز معتمد كخسارة مستقلة" else "حالة الفروقات",
                        )
                    }
                }

                AppRoutes.REPORTS -> {
                    item {
                        SectionHeader(
                            title = "التقارير السبعة (مربوطة مباشرةً بالحالة الحية)",
                            subtitle = "ستُضاف شاشات التعمق (Drill-down) والمرشحات في المرحلة 3",
                        )
                    }
                    items(uiState.reportSpecs) { spec ->
                        val liveValue = when (spec.name) {
                            "SALES" -> snapshot.netSalesIqd.formatArabic()
                            "PROFIT_AND_COGS" -> if (snapshot.currentUser.role.canViewProfitReports) snapshot.netResultAfterShortageIqd.formatArabic() else "للمالك فقط"
                            "INVENTORY" -> snapshot.totalInventoryValueIqd.formatArabic()
                            "CUSTOMER_DEBTS" -> snapshot.totalCustomerDebtIqd.formatArabic()
                            "SUPPLIER_PAYABLES" -> snapshot.totalSupplierPayableIqd.formatArabic()
                            "CASHBOXES" -> snapshot.cashboxIqd.formatArabic()
                            "SHIFTS" -> "${snapshot.shifts.size} وردية"
                            else -> "—"
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = spec.titleAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = liveValue,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.profit,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = spec.summaryAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                                Text(
                                    text = "المصدر المرجعي: ${spec.drillDownSourceAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DataRowCard(
    title: String,
    subtitle: String,
    value: String,
    meta: String,
    monoMeta: Boolean = false,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = if (monoMeta) {
                        MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono)
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EmptyHintCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}
