package com.shakilnwz.wallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras
import com.shakilnwz.wallet.ui.theme.iconForCategory

@Composable
fun TransactionRow(
    tx: Transaction,
    maskBalances: Boolean,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = WalletThemeExtras.financeColors
    val currentTx by rememberUpdatedState(tx)
    val currentOnEdit by rememberUpdatedState(onEdit)
    val currentOnDelete by rememberUpdatedState(onDelete)

    key(tx.id, tx.updatedAt) {
        var deleteTriggered by remember { mutableStateOf(false) }
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { target ->
                when (target) {
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (!deleteTriggered) {
                            deleteTriggered = true
                            currentOnDelete(currentTx)
                        }
                        true
                    }
                    SwipeToDismissBoxValue.StartToEnd -> {
                        currentOnEdit(currentTx)
                        false
                    }
                    SwipeToDismissBoxValue.Settled -> false
                }
            }
        )

        SwipeToDismissBox(
            state = dismissState,
            modifier = modifier.fillMaxWidth(),
            backgroundContent = {
                val dir = dismissState.dismissDirection
                val bgColor = when (dir) {
                    SwipeToDismissBoxValue.EndToStart -> financeColors.expenseContainer
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                }
                val align = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    contentAlignment = align
                ) {
                    when (dir) {
                        SwipeToDismissBoxValue.StartToEnd -> Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        SwipeToDismissBoxValue.EndToStart -> Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = financeColors.expense
                        )
                        SwipeToDismissBoxValue.Settled -> Unit
                    }
                }
            }
        ) {
            val isTransfer = tx.isTransfer
            val accentColor = when {
                isTransfer -> financeColors.transfer
                tx.type == TransactionType.INCOME -> financeColors.income
                else -> financeColors.expense
            }
            val containerColor = when {
                isTransfer -> financeColors.transferContainer
                tx.type == TransactionType.INCOME -> financeColors.incomeContainer
                else -> financeColors.expenseContainer
            }

            Surface(
                onClick = { currentOnEdit(currentTx) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(containerColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForCategory(tx.expCat),
                                contentDescription = tx.expCat,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = tx.benf.ifBlank { tx.expCat }
                            val subText = if (tx.expCat.isNotBlank() && tx.expCat != titleText) {
                                "${tx.expCat} · ${tx.account.displayName}"
                            } else {
                                tx.account.displayName
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tx.notes.isNotBlank()) {
                                Text(
                                    text = tx.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                    val formatted = if (maskBalances) {
                        Money.formatCurrency(tx.amountPaisa, masked = true)
                    } else {
                        sign + Money.formatCurrency(tx.amountPaisa)
                    }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.titleSmall.merge(TabularNumericStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (tx.type == TransactionType.INCOME) financeColors.income else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
