package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ShiftStatus
import com.example.ui.components.ActionModuleCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SalesBreakdownChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppRoutes
import com.example.ui.state.MarketsUiState
import com.example.ui.theme.MarketsTheme

@Composable
fun DashboardScreen(
    uiState: MarketsUiState,
    onNavigate: (String) -> Unit,
    onRunScenario: () -> Unit,
    onResetDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    val semantic = MarketsTheme.semantic
    val activeShift = snapshot.activeShift

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero executive banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(semantic.heroGradientStart, semantic.heroGradientEnd),
                                ),
                            )
                            .padding(18.dp),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snapshot.storeName,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${snapshot.exchangeRate.formatArabic()} · ${if (snapshot.scenarioExecuted) "نتائج يوم عمل كامل" else "أرصدة افتتاحية"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                                StatusPill(
                                    text = if (activeShift != null) "وردية ${ShiftStatus.OPEN.titleAr}" else "وردية مغلقة",
                                    color = if (activeShift != null) Color(0xFF043227) else Color(0xFF422700),
                                    containerColor = if (activeShift != null) Color(0xFFBDF5E3) else Color(0xFFFFE5B4),
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            // Three cashboxes strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                HeroCashboxTile(
                                    label = "صندوق الدينار",
                                    value = snapshot.cashboxIqd.formatArabic(),
                                    modifier = Modifier.weight(1f),
                                )
                                HeroCashboxTile(
                                    label = "صندوق الدولار",
                                    value = snapshot.cashboxUsd.formatUsd(),
                                    modifier = Modifier.weight(1f),
                                )
                                HeroCashboxTile(
                                    label = "إلكتروني",
                                    value = snapshot.electronicCollectionIqd.formatArabic(),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "توازن الميزانية",
                                    tint = Color(0xFF8CF0CE),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (snapshot.balanceSheetBalanced) {
                                        "الميزانية متوازنة لحظياً · الأصول = المطلوبات + الملكية (${snapshot.totalAssetsInIqd.formatArabic()})"
                                    } else {
                                        "تحذير: الميزانية غير متوازنة!"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                        }
                    }
                }
            }

            // Phase 1 interactive scenario runner card
            item {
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
                                text = "محرك التحقق من يوم العمل المرجعي (القسم 6)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(
                                text = if (snapshot.scenarioExecuted) "مطابق ✓" else "جاهز",
                                color = if (snapshot.scenarioExecuted) semantic.profit else semantic.info,
                                containerColor = if (snapshot.scenarioExecuted) semantic.profitContainer else semantic.infoContainer,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "ينفّذ الحركات الـ12 الفعلية عبر عقود النواة (البيع المختلط، المرتجع، المتوسط المرجح، التصريف، السحب، والوردية) ويحدّث جميع الشاشات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onRunScenario,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_scenario_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تشغيل السيناريو", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onResetDemo,
                                modifier = Modifier.testTag("reset_demo_inline_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تصفير", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // KPI Grid (2x2)
            item {
                SectionHeader(
                    title = "المؤشرات المالية المباشرة",
                    subtitle = "مشتقّة لحظياً من مخزن البيانات المركزي",
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard(
                            title = "صافي المبيعات",
                            value = snapshot.netSalesIqd.formatArabic(),
                            subtitle = "مرتجعات: ${snapshot.totalReturnsIqd.formatArabic()}",
                            icon = Icons.Rounded.PointOfSale,
                            accentColor = MaterialTheme.colorScheme.primary,
                            accentContainer = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppRoutes.REPORTS) },
                            testTag = "kpi_net_sales",
                        )
                        MetricCard(
                            title = if (snapshot.currentUser.role.canViewProfitReports) "الربح الإجمالي" else "COGS",
                            value = if (snapshot.currentUser.role.canViewProfitReports) {
                                snapshot.grossProfitIqd.formatArabic()
                            } else {
                                "محجوب"
                            },
                            subtitle = if (snapshot.currentUser.role.canViewProfitReports) {
                                "بعد المصروف: ${snapshot.operatingProfitIqd.formatArabic()}"
                            } else {
                                "متاح للمالك فقط"
                            },
                            icon = Icons.Rounded.TrendingUp,
                            accentColor = semantic.profit,
                            accentContainer = semantic.profitContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppRoutes.REPORTS) },
                            testTag = "kpi_gross_profit",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard(
                            title = "قيمة المخزون",
                            value = snapshot.totalInventoryValueIqd.formatArabic(),
                            subtitle = "${snapshot.products.size} أصناف مسجّلة",
                            icon = Icons.Rounded.Inventory2,
                            accentColor = semantic.info,
                            accentContainer = semantic.infoContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppRoutes.INVENTORY) },
                            testTag = "kpi_inventory_value",
                        )
                        MetricCard(
                            title = "ديون العملاء",
                            value = snapshot.totalCustomerDebtIqd.formatArabic(),
                            subtitle = "للموردين: ${snapshot.totalSupplierPayableIqd.formatArabic()}",
                            icon = Icons.Rounded.AttachMoney,
                            accentColor = semantic.warning,
                            accentContainer = semantic.warningContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppRoutes.CUSTOMERS) },
                            testTag = "kpi_customer_debt",
                        )
                    }
                }
            }

            // Sales channel chart
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SectionHeader(
                            title = "توزيع قنوات البيع",
                            subtitle = "يتحدّث فور تشغيل السيناريو أو تسجيل أي مبيعة",
                            trailingLabel = "التقارير",
                            onTrailingClick = { onNavigate(AppRoutes.REPORTS) },
                        )
                        Spacer(Modifier.height(10.dp))
                        SalesBreakdownChart(
                            cashSales = snapshot.netCashSalesIqd,
                            creditSales = snapshot.creditSalesIqd,
                            electronicSales = snapshot.electronicSalesIqd,
                        )
                    }
                }
            }

            // Roadmap & module directory
            item {
                SectionHeader(
                    title = "أقسام Markets OS",
                    subtitle = "هيكل جاهز للربط التدريجي في المراحل القادمة",
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionModuleCard(
                        title = "البنية والعقود ونتائج القسم 6",
                        subtitle = "فصل الطبقات، قواعد الدقة، التقارير الـ7، وحالة المحولات",
                        badge = "المرحلة 1",
                        icon = Icons.Rounded.Architecture,
                        badgeColor = MaterialTheme.colorScheme.primary,
                        badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                        onClick = { onNavigate(AppRoutes.ARCHITECTURE) },
                        testTag = "card_architecture",
                    )
                    ActionModuleCard(
                        title = "نقطة البيع (POS) والمشتريات",
                        subtitle = "الدفع المختلط (دينار/دولار)، الباركود، وإدارة الموردين",
                        badge = "المرحلة 2",
                        icon = Icons.Rounded.ShoppingBag,
                        badgeColor = semantic.info,
                        badgeContainer = semantic.infoContainer,
                        onClick = { onNavigate(AppRoutes.PURCHASES) },
                        testTag = "card_purchases",
                    )
                    ActionModuleCard(
                        title = "الصناديق والعملات والمصروفات",
                        subtitle = "صندوق الدينار والدولار والإلكتروني والتصريف وسحوبات المالك",
                        badge = "المرحلة 3",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        badgeColor = semantic.profit,
                        badgeContainer = semantic.profitContainer,
                        onClick = { onNavigate(AppRoutes.FINANCE) },
                        testTag = "card_finance",
                    )
                    ActionModuleCard(
                        title = "العملاء والديون والمرتجعات",
                        subtitle = "كشوفات الحسابات، التحصيل النقدي، والمرتجع المربوط بالفاتورة",
                        badge = "المرحلة 3",
                        icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                        badgeColor = semantic.warning,
                        badgeContainer = semantic.warningContainer,
                        onClick = { onNavigate(AppRoutes.RETURNS) },
                        testTag = "card_returns",
                    )
                    ActionModuleCard(
                        title = "الورديات والإغلاق وسجل التدقيق",
                        subtitle = "العدّ الفعلي، حساب الفروقات، واعتماد العجز بصورة مستقلة",
                        badge = "المرحلة 3",
                        icon = Icons.Rounded.Schedule,
                        badgeColor = semantic.info,
                        badgeContainer = semantic.infoContainer,
                        onClick = { onNavigate(AppRoutes.SHIFTS) },
                        testTag = "card_shifts",
                    )
                }
            }

            // Recent audit trail snapshot
            item {
                SectionHeader(title = "أحدث حركات سجل التدقيق")
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        snapshot.auditLog.take(5).forEachIndexed { idx, entry ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.actionTitle} · ${entry.entityRef}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${entry.actorName} — ${entry.details}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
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
private fun HeroCashboxTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
        )
    }
}
