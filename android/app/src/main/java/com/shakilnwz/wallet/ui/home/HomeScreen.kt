package com.shakilnwz.wallet.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.AccountSummary
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.ui.QuickAddMode
import com.shakilnwz.wallet.ui.components.DateUtils
import com.shakilnwz.wallet.ui.components.MonthSelectorPill
import com.shakilnwz.wallet.ui.components.TransactionRow
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras

@Composable
fun HomeScreen(
    selectedMonth: String,
    availableMonths: List<String>,
    periodSummary: AccountSummary,
    overallSummary: AccountSummary,
    recentTransactions: List<Transaction>,
    maskBalances: Boolean,
    excludeTransfers: Boolean,
    onSelectMonth: (String) -> Unit,
    onQuickAdd: (QuickAddMode) -> Unit,
    onSeeAll: () -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onScrolledStateChanged: (Boolean) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 20 }
    }
    LaunchedEffect(isScrolled) {
        onScrolledStateChanged(isScrolled)
    }

    val topFive = remember(recentTransactions) { recentTransactions.take(5) }
    val dayGroups = remember(topFive, excludeTransfers) {
        DateUtils.groupByDate(topFive, excludeTransfers)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "hero") {
            HeroBalanceCard(
                selectedMonth = selectedMonth,
                availableMonths = availableMonths,
                periodSummary = periodSummary,
                overallSummary = overallSummary,
                maskBalances = maskBalances,
                onSelectMonth = onSelectMonth
            )
        }

        item(key = "quick_actions") {
            QuickActionStrip(onQuickAdd = onQuickAdd)
        }

        item(key = "recent_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECENT ACTIVITY",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onSeeAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("See All")
                }
            }
        }

        if (dayGroups.isEmpty()) {
            item(key = "empty") {
                EmptyActivityCard(onAdd = { onQuickAdd(QuickAddMode.EXPENSE) })
            }
        } else {
            dayGroups.forEach { group ->
                item(key = "header_${group.date}") {
                    val financeColors = WalletThemeExtras.financeColors
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateUtils.formatDateDisplay(group.date),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val prefix = if (group.dayNetPaisa > 0) "+" else ""
                        val netCol = if (group.dayNetPaisa > 0) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = if (maskBalances) "৳ •••••" else prefix + Money.formatCurrency(group.dayNetPaisa),
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                            color = netCol
                        )
                    }
                }
                items(
                    items = group.transactions,
                    key = { it.id }
                ) { tx ->
                    TransactionRow(
                        tx = tx,
                        maskBalances = maskBalances,
                        onEdit = onEditTransaction,
                        onDelete = onDeleteTransaction
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    selectedMonth: String,
    availableMonths: List<String>,
    periodSummary: AccountSummary,
    overallSummary: AccountSummary,
    maskBalances: Boolean,
    onSelectMonth: (String) -> Unit
) {
    val financeColors = WalletThemeExtras.financeColors
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonthSelectorPill(
                    selectedMonth = selectedMonth,
                    availableMonths = availableMonths,
                    onSelectMonth = onSelectMonth
                )

                val statusBg = if (overallSummary.isBalanced) financeColors.incomeContainer else financeColors.warningContainer
                val statusFg = if (overallSummary.isBalanced) financeColors.income else financeColors.warning
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (overallSummary.isBalanced) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (overallSummary.isBalanced) {
                                "Balanced"
                            } else {
                                "Diff ${Money.formatCurrency(overallSummary.needBalancing, maskBalances)}"
                            },
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumericStyle),
                            fontWeight = FontWeight.Medium,
                            color = statusFg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (selectedMonth == "all") "TOTAL NET BALANCE" else "NET CASHFLOW",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = Money.formatCurrency(periodSummary.totalBalance, maskBalances),
                style = MaterialTheme.typography.headlineLarge.merge(TabularNumericStyle),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowTile(
                    label = "+ Income",
                    value = Money.formatCurrency(periodSummary.totalIncome, maskBalances),
                    accent = financeColors.income,
                    modifier = Modifier.weight(1f)
                )
                FlowTile(
                    label = "- Expense",
                    value = Money.formatCurrency(periodSummary.totalExpense, maskBalances),
                    accent = financeColors.expense,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val bankPos = overallSummary.bankBalance.coerceAtLeast(0L)
            val cashPos = overallSummary.cashBalance.coerceAtLeast(0L)
            val totalPos = bankPos + cashPos
            val bankFraction = if (totalPos > 0L) (bankPos.toFloat() / totalPos.toFloat()).coerceIn(0f, 1f) else 0.5f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Bank/MFS: ${Money.formatCurrency(overallSummary.bankBalance, maskBalances)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(financeColors.income)
                    )
                    Text(
                        text = "Cash: ${Money.formatCurrency(overallSummary.cashBalance, maskBalances)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (totalPos > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(financeColors.income)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bankFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun FlowTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(TabularNumericStyle),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionStrip(
    onQuickAdd: (QuickAddMode) -> Unit
) {
    val financeColors = WalletThemeExtras.financeColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickActionButton(
            label = "Expense",
            icon = Icons.Rounded.ArrowUpward,
            containerColor = financeColors.expenseContainer,
            contentColor = financeColors.expense,
            onClick = { onQuickAdd(QuickAddMode.EXPENSE) },
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            label = "Income",
            icon = Icons.Rounded.ArrowDownward,
            containerColor = financeColors.incomeContainer,
            contentColor = financeColors.income,
            onClick = { onQuickAdd(QuickAddMode.INCOME) },
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            label = "Transfer",
            icon = Icons.Rounded.SwapHoriz,
            containerColor = financeColors.transferContainer,
            contentColor = financeColors.transfer,
            onClick = { onQuickAdd(QuickAddMode.TRANSFER) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun EmptyActivityCard(onAdd: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No Transactions Found",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap + Add to log your first expense, income, or transfer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            FilledTonalButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Transaction")
            }
        }
    }
}
