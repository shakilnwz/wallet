package com.shakilnwz.wallet.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras

data class TrendBarEntry(
    val label: String,
    val tooltipTitle: String,
    val income: Long,
    val expense: Long
)

@Composable
fun TrendChart(
    entries: List<TrendBarEntry>,
    maskBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val financeColors = WalletThemeExtras.financeColors
    var selectedIdx by remember(entries) { mutableIntStateOf(-1) }
    val heightAnim = remember { Animatable(0f) }

    LaunchedEffect(entries) {
        heightAnim.snapTo(0f)
        heightAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    if (entries.isEmpty()) {
        Text(
            text = "No cashflow activity recorded for this period.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    val visibleEntries = remember(entries) {
        if (entries.size > 16) entries.takeLast(16) else entries
    }
    val maxVal = remember(visibleEntries) {
        visibleEntries.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val activeEntry = visibleEntries.getOrNull(selectedIdx) ?: visibleEntries.last()
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activeEntry.tooltipTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "+${Money.formatCurrency(activeEntry.income, maskBalances)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                        color = financeColors.income
                    )
                    Text(
                        text = "-${Money.formatCurrency(activeEntry.expense, maskBalances)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                        color = financeColors.expense
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val guideColor = MaterialTheme.colorScheme.outlineVariant
        val highlightBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(visibleEntries) {
                    detectTapGestures { offset ->
                        val count = visibleEntries.size
                        if (count == 0) return@detectTapGestures
                        val slotWidth = size.width / count.toFloat()
                        val tapped = (offset.x / slotWidth).toInt().coerceIn(0, count - 1)
                        selectedIdx = if (selectedIdx == tapped) -1 else tapped
                    }
                }
        ) {
            val count = visibleEntries.size
            val slotW = size.width / count.toFloat()
            val chartH = size.height - 6.dp.toPx()

            // Subtle horizontal guide lines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = chartH * (1f - frac)
                drawLine(
                    color = guideColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val progress = heightAnim.value
            val barPairW = (slotW * 0.68f).coerceAtMost(24.dp.toPx())
            val singleBarW = (barPairW / 2f - 1.5.dp.toPx()).coerceAtLeast(3.dp.toPx())
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            visibleEntries.forEachIndexed { i, entry ->
                val slotStart = i * slotW
                if (i == selectedIdx) {
                    drawRoundRect(
                        color = highlightBg,
                        topLeft = Offset(slotStart + 2.dp.toPx(), 0f),
                        size = Size((slotW - 4.dp.toPx()).coerceAtLeast(2f), chartH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }

                val centerX = slotStart + slotW / 2f
                val incH = ((entry.income.toFloat() / maxVal.toFloat()) * chartH * progress)
                    .let { if (entry.income > 0 && it < 4.dp.toPx()) 4.dp.toPx() else it }
                val expH = ((entry.expense.toFloat() / maxVal.toFloat()) * chartH * progress)
                    .let { if (entry.expense > 0 && it < 4.dp.toPx()) 4.dp.toPx() else it }

                if (incH > 0f) {
                    drawRoundRect(
                        color = financeColors.income,
                        topLeft = Offset(centerX - singleBarW - 1.5.dp.toPx(), chartH - incH),
                        size = Size(singleBarW, incH),
                        cornerRadius = radius
                    )
                }
                if (expH > 0f) {
                    drawRoundRect(
                        color = financeColors.expense,
                        topLeft = Offset(centerX + 1.5.dp.toPx(), chartH - expH),
                        size = Size(singleBarW, expH),
                        cornerRadius = radius
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Sparse x-axis labels so text never overlaps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = ((visibleEntries.size - 1) / 4).coerceAtLeast(1)
            visibleEntries.forEachIndexed { idx, item ->
                if (idx == 0 || idx == visibleEntries.lastIndex || idx % step == 0) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumericStyle),
                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
