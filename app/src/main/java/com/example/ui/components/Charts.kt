package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.IqdAmount
import com.example.ui.theme.MarketsTheme

data class BarDatum(
    val label: String,
    val value: Long,
    val color: Color,
)

@Composable
fun SalesBreakdownChart(
    cashSales: IqdAmount,
    creditSales: IqdAmount,
    electronicSales: IqdAmount,
    modifier: Modifier = Modifier,
) {
    val semantic = MarketsTheme.semantic
    val items = listOf(
        BarDatum("نقدي", cashSales.value.coerceAtLeast(0L), semantic.profit),
        BarDatum("آجل", creditSales.value.coerceAtLeast(0L), semantic.warning),
        BarDatum("إلكتروني", electronicSales.value.coerceAtLeast(0L), semantic.info),
    )
    val maxValue = items.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .padding(horizontal = 8.dp),
        ) {
            val h = size.height
            val w = size.width
            // Subtle baseline & mid-line
            drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)
            drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)

            val slot = w / items.size
            val barWidth = (slot * 0.42f).coerceAtMost(56.dp.toPx())
            items.forEachIndexed { index, datum ->
                val ratio = if (datum.value == 0L) 0.03f else (datum.value.toFloat() / maxValue.toFloat()).coerceIn(0.06f, 1f)
                val barHeight = (h - 10.dp.toPx()) * ratio
                val x = slot * index + (slot - barWidth) / 2f
                val y = h - barHeight
                drawRoundRect(
                    color = datum.color,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEach { datum ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(datum.color),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = datum.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = IqdAmount(datum.value).formatArabic(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
