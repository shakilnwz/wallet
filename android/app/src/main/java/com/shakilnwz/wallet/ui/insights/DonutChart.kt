package com.shakilnwz.wallet.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.CategoryBreakdown
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.categoryColor
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun DonutChart(
    categories: List<CategoryBreakdown>,
    palette: List<Color>,
    selectedCategory: String?,
    totalAmountPaisa: Long,
    centerTitle: String,
    maskBalances: Boolean,
    onSelectCategory: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSum = remember(categories) { categories.sumOf { it.amount }.coerceAtLeast(1L) }
    val sweepAnim = remember { Animatable(0f) }

    LaunchedEffect(categories, totalAmountPaisa) {
        sweepAnim.snapTo(0f)
        sweepAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    val selectedItem = remember(categories, selectedCategory) {
        categories.firstOrNull { it.category == selectedCategory }
    }

    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(categories, totalSum, selectedCategory) {
                    detectTapGestures { offset ->
                        if (categories.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val maxRadius = minOf(size.width, size.height) / 2f
                        val innerRadius = maxRadius * 0.45f
                        if (dist < innerRadius) {
                            onSelectCategory(null)
                            return@detectTapGestures
                        }
                        if (dist > maxRadius) return@detectTapGestures

                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (deg < 0f) deg += 360f

                        var acc = 0f
                        for (cat in categories) {
                            val slice = (cat.amount.toFloat() / totalSum.toFloat()) * 360f
                            if (deg >= acc && deg <= acc + slice) {
                                onSelectCategory(if (selectedCategory == cat.category) null else cat.category)
                                break
                            }
                            acc += slice
                        }
                    }
                }
        ) {
            val baseStroke = 26.dp.toPx()
            val selectedStroke = 34.dp.toPx()
            val inset = selectedStroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            if (categories.isEmpty()) {
                drawArc(
                    color = emptyTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )
                return@Canvas
            }

            val gapDeg = if (categories.size > 1) 2.5f else 0f
            val progress = sweepAnim.value
            var startAngle = -90f

            categories.forEachIndexed { idx, item ->
                val rawSweep = (item.amount.toFloat() / totalSum.toFloat()) * 360f * progress
                val drawSweep = (rawSweep - gapDeg).coerceAtLeast(1.5f)
                val isSelected = selectedCategory == item.category
                val col = categoryColor(idx, palette).let {
                    if (selectedCategory != null && !isSelected) it.copy(alpha = 0.35f) else it
                }
                drawArc(
                    color = col,
                    startAngle = startAngle,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = if (isSelected) selectedStroke else baseStroke,
                        cap = StrokeCap.Butt
                    )
                )
                startAngle += rawSweep
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (selectedItem != null) {
                Text(
                    text = selectedItem.category,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = Money.formatCurrency(selectedItem.amount, maskBalances),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumericStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${selectedItem.percentage}%",
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumericStyle),
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = centerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = Money.formatCurrency(totalAmountPaisa, maskBalances),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumericStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}
