package com.shakilnwz.wallet.ui.quickadd

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras

@Composable
fun TactileKeypad(
    currentVal: String,
    onValChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val financeColors = WalletThemeExtras.financeColors

    fun pressDigit(d: Int) {
        Money.appendDigit(currentVal, d)?.let { next ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValChange(next)
        }
    }

    fun pressDot() {
        Money.appendDot(currentVal)?.let { next ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValChange(next)
        }
    }

    fun pressQuick(taka: Long) {
        Money.quickAddTaka(currentVal, taka)?.let { next ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValChange(next)
        }
    }

    fun pressBackspace() {
        if (currentVal.isNotEmpty()) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValChange(Money.backspace(currentVal))
        }
    }

    fun clearAll() {
        if (currentVal.isNotEmpty()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onValChange("")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick increment chips + AC
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(100L to "+100", 500L to "+500", 1000L to "+1k", 5000L to "+5k").forEach { (amt, label) ->
                QuickChipKey(
                    label = label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = { pressQuick(amt) },
                    modifier = Modifier.weight(1f)
                )
            }
            QuickChipKey(
                label = "AC",
                color = financeColors.expense,
                onClick = { clearAll() },
                modifier = Modifier.weight(1f)
            )
        }

        // Rows 1-3
        val rows = listOf(
            listOf(1, 2, 3),
            listOf(4, 5, 6),
            listOf(7, 8, 9)
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { digit ->
                    KeypadKey(
                        onClick = { pressDigit(digit) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumericStyle),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Row 4: . , 0 , Backspace (long press to clear)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KeypadKey(
                onClick = { pressDot() },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = ".",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            KeypadKey(
                onClick = { pressDigit(0) },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumericStyle),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            KeypadKey(
                onClick = { pressBackspace() },
                onLongClick = { clearAll() },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Backspace (hold to clear)",
                    tint = financeColors.expense,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickChipKey(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.merge(TabularNumericStyle),
                fontWeight = FontWeight.Medium,
                color = color
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadKey(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box(
            modifier = Modifier.padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
