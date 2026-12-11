package com.shakilnwz.wallet.ui.quickadd

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.ui.QuickAddDraft
import com.shakilnwz.wallet.ui.QuickAddMode
import com.shakilnwz.wallet.ui.components.DateUtils
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras
import com.shakilnwz.wallet.ui.theme.iconForCategory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(
    draft: QuickAddDraft,
    onDismiss: () -> Unit,
    onSwitchMode: (QuickAddMode) -> Unit,
    onUpdateDraft: ((QuickAddDraft) -> QuickAddDraft) -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onSwapTransfer: () -> Unit,
    onSave: () -> Unit
) {
    if (!draft.isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val financeColors = WalletThemeExtras.financeColors

    var showCustomCatInput by remember(draft.isOpen, draft.mode) { mutableStateOf(false) }
    var customCatText by remember(draft.isOpen, draft.mode) { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    var benfFocused by remember { mutableStateOf(false) }
    var notesFocused by remember { mutableStateOf(false) }
    var catFocused by remember { mutableStateOf(false) }
    val textFieldFocused = benfFocused || notesFocused || catFocused

    val accentColor = when (draft.mode) {
        QuickAddMode.EXPENSE -> financeColors.expense
        QuickAddMode.INCOME -> financeColors.income
        QuickAddMode.TRANSFER -> financeColors.transfer
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val title = when {
                    draft.editingTransferPairId != null -> "Edit Transfer"
                    draft.editingId != null -> "Edit Transaction"
                    draft.mode == QuickAddMode.TRANSFER -> "Transfer Funds"
                    else -> "Add Transaction"
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Scrollable form body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mode Segmented Row (locked when editing an existing transfer)
                if (draft.editingTransferPairId == null) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        QuickAddMode.entries.forEachIndexed { idx, mode ->
                            val label = when (mode) {
                                QuickAddMode.EXPENSE -> "Expense"
                                QuickAddMode.INCOME -> "Income"
                                QuickAddMode.TRANSFER -> "Transfer"
                            }
                            SegmentedButton(
                                selected = draft.mode == mode,
                                onClick = {
                                    focusManager.clearFocus()
                                    onSwitchMode(mode)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = QuickAddMode.entries.size
                                )
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }

                // Live Amount Display (tap to restore tactile keypad)
                val pulseScale by animateFloatAsState(
                    targetValue = if (draft.amountRaw.isNotEmpty()) 1.0f else 0.98f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                    label = "amount_scale"
                )
                Surface(
                    onClick = { focusManager.clearFocus() },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (draft.errorMessage != null) financeColors.expense else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "৳ ${Money.formatInputGrouping(draft.amountRaw)}",
                        style = MaterialTheme.typography.headlineMedium.merge(TabularNumericStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (draft.amountRaw.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .scale(pulseScale)
                    )
                }

                // Transfer Direction OR Category Chips
                if (draft.mode == QuickAddMode.TRANSFER) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("From", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = draft.transferFrom.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                focusManager.clearFocus()
                                onSwapTransfer()
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Swap Accounts",
                                    tint = financeColors.transfer
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("To", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = draft.transferTo.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = financeColors.income
                                )
                            }
                        }
                    }
                } else {
                    // Categories
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(draft.recentCategories, key = { it }) { cat ->
                            FilterChip(
                                selected = draft.category == cat,
                                onClick = {
                                    focusManager.clearFocus()
                                    onUpdateDraft { it.copy(category = cat) }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForCategory(cat),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                        item(key = "_new_cat") {
                            FilterChip(
                                selected = showCustomCatInput,
                                onClick = { showCustomCatInput = !showCustomCatInput },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("New") }
                            )
                        }
                    }

                    AnimatedVisibility(visible = showCustomCatInput) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customCatText,
                                onValueChange = { customCatText = it },
                                label = { Text("New category") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    onAddCustomCategory(customCatText)
                                    customCatText = ""
                                    showCustomCatInput = false
                                    focusManager.clearFocus()
                                }),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { catFocused = it.isFocused }
                            )
                            Button(
                                onClick = {
                                    onAddCustomCategory(customCatText)
                                    customCatText = ""
                                    showCustomCatInput = false
                                    focusManager.clearFocus()
                                }
                            ) {
                                Text("Add")
                            }
                        }
                    }

                    // Payee
                    OutlinedTextField(
                        value = draft.benf,
                        onValueChange = { valStr -> onUpdateDraft { it.copy(benf = valStr) } },
                        label = {
                            Text(if (draft.mode == QuickAddMode.INCOME) "Received from (optional)" else "Paid to (optional)")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { benfFocused = it.isFocused }
                    )

                    if (draft.recentBeneficiaries.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(draft.recentBeneficiaries.take(8), key = { it }) { benf ->
                                SuggestionChip(
                                    onClick = {
                                        onUpdateDraft { it.copy(benf = benf) }
                                        focusManager.clearFocus()
                                    },
                                    label = { Text(benf, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { valStr -> onUpdateDraft { it.copy(notes = valStr) } },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { notesFocused = it.isFocused }
                )

                // Date Row + Account Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val today = DateUtils.todayIso()
                    val yesterday = LocalDate.now().minusDays(1).toString()

                    FilterChip(
                        selected = false,
                        onClick = {
                            focusManager.clearFocus()
                            showDatePicker = true
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(DateUtils.formatDateDisplay(draft.dateIso), maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = draft.dateIso == today,
                        onClick = {
                            focusManager.clearFocus()
                            onUpdateDraft { it.copy(dateIso = today) }
                        },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = draft.dateIso == yesterday,
                        onClick = {
                            focusManager.clearFocus()
                            onUpdateDraft { it.copy(dateIso = yesterday) }
                        },
                        label = { Text("Yest.") }
                    )
                }

                if (draft.mode != QuickAddMode.TRANSFER) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AccountType.entries.forEachIndexed { idx, acc ->
                            SegmentedButton(
                                selected = draft.account == acc,
                                onClick = {
                                    focusManager.clearFocus()
                                    onUpdateDraft { it.copy(account = acc) }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AccountType.entries.size
                                )
                            ) {
                                Text(acc.displayName)
                            }
                        }
                    }
                }

                // Smart IME handoff: collapse keypad whenever a text field has focus
                AnimatedVisibility(
                    visible = !textFieldFocused,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    TactileKeypad(
                        currentVal = draft.amountRaw,
                        onValChange = { next -> onUpdateDraft { it.copy(amountRaw = next) } }
                    )
                }
            }

            if (draft.errorMessage != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = draft.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = financeColors.expense
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val saveLabel = when {
                draft.editingId != null || draft.editingTransferPairId != null -> "Save Changes"
                draft.mode == QuickAddMode.INCOME -> "Save Income"
                draft.mode == QuickAddMode.TRANSFER -> "Save Transfer"
                else -> "Save Expense"
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSave()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(saveLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(draft.dateIso) {
            runCatching {
                LocalDate.parse(draft.dateIso)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrElse {
                LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onUpdateDraft { it.copy(dateIso = picked.toString()) }
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
