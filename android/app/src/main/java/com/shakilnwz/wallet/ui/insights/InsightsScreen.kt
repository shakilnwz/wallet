package com.shakilnwz.wallet.ui.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.AccountSummary
import com.shakilnwz.wallet.domain.DailyTotal
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.MonthlySummary
import com.shakilnwz.wallet.domain.MonthlyTrend
import com.shakilnwz.wallet.domain.TransactionType
import com.shakilnwz.wallet.ui.components.DateUtils
import com.shakilnwz.wallet.ui.components.MonthSelectorPill
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras
import com.shakilnwz.wallet.ui.theme.categoryColor
import com.shakilnwz.wallet.ui.theme.iconForCategory
import java.util.Locale

@Composable
fun InsightsScreen(
    selectedMonth: String,
    availableMonths: List<String>,
    monthlySummary: MonthlySummary,
    overallSummary: AccountSummary,
    dailyTrend: List<DailyTotal>,
    monthlyTrend: List<MonthlyTrend>,
    maskBalances: Boolean,
    onSelectMonth: (String) -> Unit,
    onDrillDownCategory: (category: String, type: TransactionType) -> Unit
) {
    val financeColors = WalletThemeExtras.financeColors
    var showIncome by remember { mutableStateOf(false) }
    var selectedSlice by remember(selectedMonth, showIncome) { mutableStateOf<String?>(null) }

    val activeCategories = if (showIncome) monthlySummary.incomeCategories else monthlySummary.categories
    val activeType = if (showIncome) TransactionType.INCOME else TransactionType.EXPENSE
    val activeTotal = if (showIncome) monthlySummary.income else monthlySummary.expense

    val trendEntries = remember(selectedMonth, dailyTrend, monthlyTrend) {
        if (selectedMonth == "all") {
            monthlyTrend.map {
                TrendBarEntry(
                    label = DateUtils.formatShortMonth(it.month),
                    tooltipTitle = DateUtils.formatMonthDisplay(it.month),
                    income = it.income,
                    expense = it.expense
                )
            }
        } else {
            dailyTrend.map {
                val dayPart = it.date.takeLast(2)
                TrendBarEntry(
                    label = dayPart,
                    tooltipTitle = DateUtils.formatDateDisplay(it.date),
                    income = it.income,
                    expense = it.expense
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "month_pill") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                MonthSelectorPill(
                    selectedMonth = selectedMonth,
                    availableMonths = availableMonths,
                    onSelectMonth = onSelectMonth
                )
            }
        }

        // 1. Cashflow Overview Card
        item(key = "cashflow") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cashflow Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (monthlySummary.income > 0L) {
                            val savingsRate =
                                (monthlySummary.income - monthlySummary.expense).toDouble() / monthlySummary.income.toDouble() * 100.0
                            val badgeFg = if (savingsRate >= 0) financeColors.income else financeColors.expense
                            val badgeBg = if (savingsRate >= 0) financeColors.incomeContainer else financeColors.expenseContainer
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = String.format(Locale.ENGLISH, "Saved %.1f%%", savingsRate),
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumericStyle),
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile(
                            label = "Income",
                            value = Money.formatCurrency(monthlySummary.income, maskBalances),
                            accent = financeColors.income,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Expense",
                            value = Money.formatCurrency(monthlySummary.expense, maskBalances),
                            accent = financeColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Net",
                            value = Money.formatCurrency(monthlySummary.balance, maskBalances),
                            accent = if (monthlySummary.balance >= 0L) financeColors.income else financeColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val flowSum = monthlySummary.income + monthlySummary.expense
                    if (flowSum > 0L) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val incShare = (monthlySummary.income.toFloat() / flowSum.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(financeColors.expense)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(incShare)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(financeColors.income)
                            )
                        }
                    }
                }
            }
        }

        // 2. Category Breakdown Card with Donut Chart
        item(key = "categories") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "By Category",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = !showIncome,
                                onClick = { showIncome = false },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) {
                                Text("Expense")
                            }
                            SegmentedButton(
                                selected = showIncome,
                                onClick = { showIncome = true },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text("Income")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    DonutChart(
                        categories = activeCategories,
                        palette = financeColors.categoryPalette,
                        selectedCategory = selectedSlice,
                        totalAmountPaisa = activeTotal,
                        centerTitle = if (showIncome) "Total Income" else "Total Expense",
                        maskBalances = maskBalances,
                        onSelectCategory = { selectedSlice = it }
                    )

                    if (selectedSlice != null) {
                        TextButton(
                            onClick = { onDrillDownCategory(selectedSlice!!, activeType) }
                        ) {
                            Text("View \"$selectedSlice\" in Ledger")
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (activeCategories.isEmpty()) {
                        Text(
                            text = if (showIncome) "No income recorded for this period." else "No expenses recorded for this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            activeCategories.forEachIndexed { idx, cat ->
                                val barColor = if (showIncome && idx == 0) {
                                    financeColors.income
                                } else {
                                    categoryColor(idx, financeColors.categoryPalette)
                                }
                                val isHighlighted = selectedSlice == cat.category
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isHighlighted) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        Color.Transparent
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedSlice = if (isHighlighted) null else cat.category
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(
                                            horizontal = if (isHighlighted) 10.dp else 2.dp,
                                            vertical = 6.dp
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = iconForCategory(cat.category),
                                                    contentDescription = null,
                                                    tint = barColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = cat.category,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${Money.formatCurrency(cat.amount, maskBalances)} (${cat.percentage}%)",
                                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = "Open in Ledger",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable { onDrillDownCategory(cat.category, activeType) }
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { (cat.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape),
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Trend Chart Card
        item(key = "trend") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedMonth == "all") "Monthly Cashflow Trend" else "Daily Cashflow Trend",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap bars",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TrendChart(
                        entries = trendEntries,
                        maskBalances = maskBalances
                    )
                }
            }
        }

        // 4. All-Time Account Holdings Card
        item(key = "holdings") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Account Holdings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "All-Time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "Bank / MFS",
                            value = Money.formatCurrency(overallSummary.bankBalance, maskBalances),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Cash Holdings",
                            value = Money.formatCurrency(overallSummary.cashBalance, maskBalances),
                            accent = financeColors.income,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val absBank = overallSummary.bankBalance.coerceAtLeast(0L)
                    val absCash = overallSummary.cashBalance.coerceAtLeast(0L)
                    if (absBank + absCash > 0L) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val bankShare = (absBank.toFloat() / (absBank + absCash).toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(financeColors.income)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bankShare)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.merge(TabularNumericStyle),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
