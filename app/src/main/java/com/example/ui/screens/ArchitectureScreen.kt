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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.MarketsUiState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MarketsTheme

@Composable
fun ArchitectureScreen(
    uiState: MarketsUiState,
    onRunScenario: () -> Unit,
    onSimulateBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MarketsTheme.semantic
    val report = uiState.scenarioReport

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Layer architecture overview
            item {
                SectionHeader(
                    title = "المعمارية النظيفة (Phase 1 Foundation)",
                    subtitle = "فصل تام يسمح باستبدال طبقة البيانات والطرفيات دون هدم الواجهات",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LayerRow(
                            badge = "UI",
                            title = "ui/ (Jetpack Compose + M3 + MVVM)",
                            desc = "شاشات RTL متجاوبة تقرأ UiState وتطلق أوامر فقط؛ بلا منطق مالي أو أرقام ثابتة.",
                            color = semantic.info,
                            bg = semantic.infoContainer,
                        )
                        LayerRow(
                            badge = "DOMAIN",
                            title = "domain/ (Pure Kotlin — صفر Android)",
                            desc = "Money/CostMicroIqd، الحسابات الحتمية، العقود (Repositories & Ports)، وسيناريو القسم 6.",
                            color = MaterialTheme.colorScheme.primary,
                            bg = MaterialTheme.colorScheme.primaryContainer,
                        )
                        LayerRow(
                            badge = "DATA",
                            title = "data/ (محولات قابلة للاستبدال)",
                            desc = "حالياً DemoMarketsStore + SimulatedPorts؛ مستقبلاً SQLite WAL + ESC/POS عبر AppContainer فقط.",
                            color = semantic.warning,
                            bg = semantic.warningContainer,
                        )
                    }
                }
            }

            // Money & rounding rules
            item {
                SectionHeader(
                    title = "قواعد دقة الأموال والكميات والتحويل",
                    subtitle = "مطبّقة في domain/model/Money.kt بدون أي Float أو Double",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RuleBullet("الدينار العراقي (IqdAmount)", "Long صحيح لوحدة الدينار الكاملة في الفواتير والصناديق والديون.")
                        RuleBullet("تكلفة الوحدة (CostMicroIqd)", "Long مقيَّس × 10,000 (4 خانات عشرية) لمنع انحراف المتوسط المرجح المتحرك.")
                        RuleBullet("الدولار الأمريكي (UsdAmount)", "Long بالسنت (× 100) مع تنسيق دقيق ومنع كسور الفاصلة العائمة.")
                        RuleBullet("سعر الصرف (ExchangeRate)", "لقطة محفوظة داخل كل حركة بتقريب HALF_UP (افتراضي: 1$ = 1,500 د.ع).")
                        RuleBullet("تقريب النقد الفعلي", "دالة اختيارية للتقريب لأقرب 100 / 250 / 500 د.ع حسب سياسة المحل.")
                        RuleBullet("الكميات ومنع التكرار", "Long للوحدة الكاملة حالياً + UUID لكل سجل + مفتاح Idempotency لكل عملية.")
                    }
                }
            }

            // Section 6 Live Verification Report
            item {
                SectionHeader(
                    title = "جدول مطابقة سيناريو القسم 6",
                    subtitle = "تنفيذ حي للحركات الـ12 عبر المستودعات ومقارنتها بالنتائج المرجعية",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        if (report == null) {
                            Text(
                                text = "اضغط على «تشغيل والتحقق الآن» لتنفيذ الحركات الـ12 ومطابقة الأرصدة الـ19 وتوازن الميزانية تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onRunScenario,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("arch_run_scenario_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تشغيل والتحقق الآن")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    text = if (report.allPassed) "جميع الفحوصات مطابقة (100%)" else "توجد فروقات تحتاج مراجعة",
                                    color = if (report.allPassed) semantic.profit else semantic.danger,
                                    containerColor = if (report.allPassed) semantic.profitContainer else semantic.dangerContainer,
                                )
                                Text(
                                    text = "${report.checks.count { it.matched }}/${report.checks.size}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            report.checks.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (item.matched) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        contentDescription = if (item.matched) "مطابق" else "غير مطابق",
                                        tint = if (item.matched) semantic.profit else semantic.danger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.labelAr,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "المرجعي: ${item.expectedAr} · الفعلي: ${item.actualAr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7 Reports specification
            item {
                SectionHeader(
                    title = "مواصفات التقارير السبعة المعتمدة",
                    subtitle = "كل رقم قابل للرجوع (Drill-down) إلى الحركات التي كوّنته",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        uiState.reportSpecs.forEachIndexed { idx, spec ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Column {
                                Text(
                                    text = "${idx + 1}. ${spec.titleAr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = spec.summaryAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(2.dp))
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

            // Hardware & infrastructure ports status
            item {
                SectionHeader(
                    title = "محولات الأجهزة والنسخ الاحتياطي (Ports)",
                    subtitle = "عقود مفصولة جاهزة لاستبدالها في المراحل الإنتاجية",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        uiState.portStatuses.forEachIndexed { idx, port ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = port.titleAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = port.portName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = port.detailAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(
                                    text = port.mode.labelAr,
                                    color = semantic.warning,
                                    containerColor = semantic.warningContainer,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "آخر حالة نسخ احتياطي: ${uiState.backupStatusLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSimulateBackup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simulate_backup_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("اختبار عقد النسخ الاحتياطي (محاكاة)")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LayerRow(
    badge: String,
    title: String,
    desc: String,
    color: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg.copy(alpha = 0.55f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StatusPill(text = badge, color = color, containerColor = bg)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(text = desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RuleBullet(title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Rounded.Straighten,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
