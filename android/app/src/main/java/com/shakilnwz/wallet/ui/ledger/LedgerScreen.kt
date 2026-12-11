package com.shakilnwz.wallet.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.QueryFilter
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import com.shakilnwz.wallet.ui.components.DateUtils
import com.shakilnwz.wallet.ui.components.MonthSelectorPill
import com.shakilnwz.wallet.ui.components.TransactionRow
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras

@Composable
fun LedgerScreen(
    selectedMonth: String,
    availableMonths: List<String>,
    filter: QueryFilter,
    transactions: List<Transaction>,
    maskBalances: Boolean,
    excludeTransfers: Boolean,
    onSelectMonth: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onAccountChange: (String) -> Unit,
    onClearCategory: () -> Unit,
    onResetFilters: () -> Unit,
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

    val dayGroups = remember(transactions, excludeTransfers) {
        DateUtils.groupByDate(transactions, excludeTransfers)
    }

    val netPaisa = remember(transactions, excludeTransfers) {
        transactions.sumOf { tx ->
            if (excludeTransfers && tx.isTransfer) 0L
            else if (tx.type == TransactionType.INCOME) tx.amountPaisa else -tx.amountPaisa
        }
    }

    val hasFilters = filter.search.isNotBlank() ||
        filter.type.isNotBlank() ||
        filter.account.isNotBlank() ||
        filter.category.isNotBlank()

    val financeColors = WalletThemeExtras.financeColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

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

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = filter.search,
            onValueChange = onSearchChange,
            placeholder = { Text("Search payee, category, notes...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (filter.search.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear Search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filter.category.isNotBlank()) {
                item(key = "cat_chip") {
                    InputChip(
                        selected = true,
                        onClick = onClearCategory,
                        label = { Text(filter.category) },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear category", modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }
            item(key = "type_all") {
                FilterChip(
                    selected = filter.type.isBlank(),
                    onClick = { onTypeChange("") },
                    label = { Text("All") }
                )
            }
            item(key = "type_exp") {
                FilterChip(
                    selected = filter.type == TransactionType.EXPENSE.wireValue,
                    onClick = {
                        onTypeChange(if (filter.type == TransactionType.EXPENSE.wireValue) "" else TransactionType.EXPENSE.wireValue)
                    },
                    label = { Text("Expense") }
                )
            }
            item(key = "type_inc") {
                FilterChip(
                    selected = filter.type == TransactionType.INCOME.wireValue,
                    onClick = {
                        onTypeChange(if (filter.type == TransactionType.INCOME.wireValue) "" else TransactionType.INCOME.wireValue)
                    },
                    label = { Text("Income") }
                )
            }
            item(key = "type_transfer") {
                FilterChip(
                    selected = filter.type == "transfer",
                    onClick = {
                        onTypeChange(if (filter.type == "transfer") "" else "transfer")
                    },
                    label = { Text("Transfer") }
                )
            }
            item(key = "acc_bank") {
                FilterChip(
                    selected = filter.account == AccountType.BANK.wireValue,
                    onClick = {
                        onAccountChange(if (filter.account == AccountType.BANK.wireValue) "" else AccountType.BANK.wireValue)
                    },
                    label = { Text(AccountType.BANK.displayName) }
                )
            }
            item(key = "acc_cash") {
                FilterChip(
                    selected = filter.account == AccountType.CASH.wireValue,
                    onClick = {
                        onAccountChange(if (filter.account == AccountType.CASH.wireValue) "" else AccountType.CASH.wireValue)
                    },
                    label = { Text(AccountType.CASH.displayName) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val noun = if (transactions.size == 1) "entry" else "entries"
            val prefix = if (netPaisa > 0) "+" else ""
            val netDisplay = if (maskBalances) "৳ •••••" else prefix + Money.formatCurrency(netPaisa)
            Text(
                text = "${transactions.size} $noun · Net $netDisplay",
                style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasFilters) {
                TextButton(
                    onClick = onResetFilters,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Reset")
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (dayGroups.isEmpty()) {
                item(key = "empty") {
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
                                text = if (hasFilters) "No Matching Transactions" else "No Transactions Found",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (hasFilters) "Try clearing filters or changing your search." else "Tap + Add to log an entry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                dayGroups.forEach { group ->
                    item(key = "hdr_${group.date}") {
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
}
