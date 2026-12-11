package com.shakilnwz.wallet.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.data.migration.GioLegacyMigrator
import com.shakilnwz.wallet.data.migration.MigrationResult
import com.shakilnwz.wallet.data.prefs.ThemeMode
import com.shakilnwz.wallet.data.prefs.UserPrefs
import com.shakilnwz.wallet.data.prefs.UserPrefsStore
import com.shakilnwz.wallet.domain.AccountSummary
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Categories
import com.shakilnwz.wallet.domain.DailyTotal
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.MonthlySummary
import com.shakilnwz.wallet.domain.MonthlyTrend
import com.shakilnwz.wallet.domain.QueryFilter
import com.shakilnwz.wallet.domain.SyncStats
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import com.shakilnwz.wallet.ui.components.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuickAddMode {
    EXPENSE,
    INCOME,
    TRANSFER
}

data class QuickAddDraft(
    val isOpen: Boolean = false,
    val editingId: String? = null,
    val editingTransferPairId: String? = null,
    val mode: QuickAddMode = QuickAddMode.EXPENSE,
    val amountRaw: String = "",
    val category: String = Categories.defaultExpenseCategories.first(),
    val benf: String = "",
    val notes: String = "",
    val account: AccountType = AccountType.BANK,
    val transferFrom: AccountType = AccountType.BANK,
    val transferTo: AccountType = AccountType.CASH,
    val dateIso: String = DateUtils.todayIso(),
    val errorMessage: String? = null,
    val recentCategories: List<String> = Categories.defaultExpenseCategories,
    val recentBeneficiaries: List<String> = emptyList()
)

data class LedgerControls(
    val type: String = "",
    val account: String = "",
    val category: String = "",
    val search: String = ""
)

data class SnackbarEvent(
    val message: String,
    val isError: Boolean = false,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModel(
    private val repository: WalletRepository,
    private val prefsStore: UserPrefsStore,
    private val migrator: GioLegacyMigrator,
    private val onDataMutated: () -> Unit = {}
) : ViewModel() {

    val userPrefs: StateFlow<UserPrefs> = prefsStore.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPrefs()
    )

    private val _selectedMonth = MutableStateFlow(DateUtils.currentMonthIso())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _ledgerControls = MutableStateFlow(LedgerControls())
    val ledgerControls: StateFlow<LedgerControls> = _ledgerControls.asStateFlow()

    val availableMonths: StateFlow<List<String>> = repository.observeAvailableMonths().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val periodSummary: StateFlow<AccountSummary> = combine(
        _selectedMonth,
        userPrefs
    ) { month, prefs ->
        month to prefs.excludeTransfersFromInsights
    }.flatMapLatest { (month, excludeTransfers) ->
        repository.observeAccountSummary(month, excludeTransfers)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountSummary()
    )

    val overallSummary: StateFlow<AccountSummary> = userPrefs.flatMapLatest { prefs ->
        repository.observeOverallSummary(excludeTransfers = prefs.excludeTransfersFromInsights)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountSummary()
    )

    val monthlySummary: StateFlow<MonthlySummary> = combine(
        _selectedMonth,
        userPrefs
    ) { month, prefs ->
        month to prefs.excludeTransfersFromInsights
    }.flatMapLatest { (month, excludeTransfers) ->
        repository.observeMonthlySummary(month, excludeTransfers)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonthlySummary(month = DateUtils.currentMonthIso())
    )

    val dailyTrend: StateFlow<List<DailyTotal>> = combine(
        _selectedMonth,
        userPrefs
    ) { month, prefs ->
        month to prefs.excludeTransfersFromInsights
    }.flatMapLatest { (month, excludeTransfers) ->
        repository.observeDailyTrend(month, excludeTransfers)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val monthlyTrend: StateFlow<List<MonthlyTrend>> = userPrefs.flatMapLatest { prefs ->
        repository.observeMonthlyTrend(excludeTransfers = prefs.excludeTransfersFromInsights)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val homeTransactions: StateFlow<List<Transaction>> = _selectedMonth.flatMapLatest { month ->
        repository.observeTransactions(QueryFilter(month = month))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val ledgerFilter: StateFlow<QueryFilter> = combine(
        _selectedMonth,
        _ledgerControls
    ) { month, c ->
        QueryFilter(
            month = month,
            type = c.type,
            account = c.account,
            category = c.category,
            search = c.search
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QueryFilter(month = DateUtils.currentMonthIso())
    )

    val ledgerTransactions: StateFlow<List<Transaction>> = ledgerFilter.flatMapLatest { filter ->
        repository.observeTransactions(filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val syncStats: StateFlow<SyncStats> = repository.observeSyncStats().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncStats()
    )

    private val _quickAddDraft = MutableStateFlow(QuickAddDraft())
    val quickAddDraft: StateFlow<QuickAddDraft> = _quickAddDraft.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

    fun selectMonth(month: String) {
        _selectedMonth.value = month
    }

    fun updateLedgerSearch(query: String) {
        _ledgerControls.update { it.copy(search = query) }
    }

    fun updateLedgerType(type: String) {
        _ledgerControls.update { it.copy(type = type) }
    }

    fun updateLedgerAccount(account: String) {
        _ledgerControls.update { it.copy(account = account) }
    }

    fun clearLedgerCategory() {
        _ledgerControls.update { it.copy(category = "") }
    }

    fun resetLedgerFilters() {
        _ledgerControls.value = LedgerControls()
    }

    fun drillDownCategory(category: String, type: TransactionType) {
        _ledgerControls.value = LedgerControls(
            type = type.wireValue,
            account = "",
            category = category,
            search = ""
        )
    }

    fun openQuickAdd(mode: QuickAddMode = QuickAddMode.EXPENSE) {
        viewModelScope.launch {
            val txType = if (mode == QuickAddMode.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
            val cats = repository.recentCategories(txType)
            val benfs = repository.recentBeneficiaries(txType)
            _quickAddDraft.value = QuickAddDraft(
                isOpen = true,
                editingId = null,
                editingTransferPairId = null,
                mode = mode,
                amountRaw = "",
                category = cats.firstOrNull() ?: "Other",
                benf = "",
                notes = "",
                account = AccountType.BANK,
                transferFrom = AccountType.BANK,
                transferTo = AccountType.CASH,
                dateIso = DateUtils.todayIso(),
                errorMessage = null,
                recentCategories = cats,
                recentBeneficiaries = benfs
            )
        }
    }

    fun openEdit(tx: Transaction) {
        viewModelScope.launch {
            if (tx.isTransfer && tx.transferPairId != null) {
                val counterpart = repository.getTransferCounterpart(tx)
                val (fromAcc, toAcc) = if (tx.type == TransactionType.EXPENSE) {
                    tx.account to (counterpart?.account ?: oppositeAccount(tx.account))
                } else {
                    (counterpart?.account ?: oppositeAccount(tx.account)) to tx.account
                }
                _quickAddDraft.value = QuickAddDraft(
                    isOpen = true,
                    editingId = tx.id,
                    editingTransferPairId = tx.transferPairId,
                    mode = QuickAddMode.TRANSFER,
                    amountRaw = Money.toInput(tx.amountPaisa),
                    category = Categories.TRANSFER_CATEGORY,
                    benf = "",
                    notes = tx.notes,
                    account = tx.account,
                    transferFrom = fromAcc,
                    transferTo = toAcc,
                    dateIso = tx.date,
                    errorMessage = null
                )
            } else {
                val cats = repository.recentCategories(tx.type).toMutableList()
                if (tx.expCat.isNotBlank() && !cats.contains(tx.expCat)) {
                    cats.add(0, tx.expCat)
                }
                val benfs = repository.recentBeneficiaries(tx.type)
                val mode = if (tx.type == TransactionType.INCOME) QuickAddMode.INCOME else QuickAddMode.EXPENSE
                _quickAddDraft.value = QuickAddDraft(
                    isOpen = true,
                    editingId = tx.id,
                    editingTransferPairId = null,
                    mode = mode,
                    amountRaw = Money.toInput(tx.amountPaisa),
                    category = tx.expCat.ifBlank { cats.firstOrNull() ?: "Other" },
                    benf = if (tx.benf == tx.expCat) "" else tx.benf,
                    notes = tx.notes,
                    account = tx.account,
                    transferFrom = AccountType.BANK,
                    transferTo = AccountType.CASH,
                    dateIso = tx.date,
                    errorMessage = null,
                    recentCategories = cats,
                    recentBeneficiaries = benfs
                )
            }
        }
    }

    fun closeQuickAdd() {
        _quickAddDraft.update { it.copy(isOpen = false, errorMessage = null) }
    }

    fun switchQuickAddMode(mode: QuickAddMode) {
        val current = _quickAddDraft.value
        if (current.mode == mode || current.editingTransferPairId != null) return

        if (mode == QuickAddMode.TRANSFER) {
            _quickAddDraft.update {
                it.copy(
                    mode = QuickAddMode.TRANSFER,
                    errorMessage = null
                )
            }
        } else {
            viewModelScope.launch {
                val txType = if (mode == QuickAddMode.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                val cats = repository.recentCategories(txType)
                val benfs = repository.recentBeneficiaries(txType)
                _quickAddDraft.update {
                    it.copy(
                        mode = mode,
                        category = cats.firstOrNull() ?: "Other",
                        recentCategories = cats,
                        recentBeneficiaries = benfs,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun updateDraft(transform: (QuickAddDraft) -> QuickAddDraft) {
        _quickAddDraft.update { transform(it).copy(errorMessage = null) }
    }

    fun addCustomCategory(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        _quickAddDraft.update { draft ->
            val updated = if (draft.recentCategories.any { it.equals(name, ignoreCase = true) }) {
                draft.recentCategories
            } else {
                listOf(name) + draft.recentCategories
            }
            draft.copy(
                category = name,
                recentCategories = updated,
                errorMessage = null
            )
        }
    }

    fun swapTransferDirection() {
        _quickAddDraft.update {
            it.copy(
                transferFrom = it.transferTo,
                transferTo = it.transferFrom,
                errorMessage = null
            )
        }
    }

    fun saveDraft() {
        val draft = _quickAddDraft.value
        val amountPaisa = Money.parsePaisa(draft.amountRaw)
        if (amountPaisa == null || amountPaisa <= 0L) {
            _quickAddDraft.update { it.copy(errorMessage = "Enter an amount above ৳0") }
            return
        }

        viewModelScope.launch {
            runCatching {
                when (draft.mode) {
                    QuickAddMode.TRANSFER -> {
                        require(draft.transferFrom != draft.transferTo) {
                            "Source and destination accounts must differ"
                        }
                        if (draft.editingTransferPairId != null) {
                            repository.updateTransfer(
                                pairId = draft.editingTransferPairId,
                                fromAccount = draft.transferFrom,
                                toAccount = draft.transferTo,
                                amountPaisa = amountPaisa,
                                date = draft.dateIso,
                                notes = draft.notes
                            )
                        } else {
                            repository.addTransfer(
                                fromAccount = draft.transferFrom,
                                toAccount = draft.transferTo,
                                amountPaisa = amountPaisa,
                                date = draft.dateIso,
                                notes = draft.notes
                            )
                        }
                    }

                    QuickAddMode.EXPENSE, QuickAddMode.INCOME -> {
                        val txType = if (draft.mode == QuickAddMode.INCOME) {
                            TransactionType.INCOME
                        } else {
                            TransactionType.EXPENSE
                        }
                        if (draft.editingId != null) {
                            val existing = repository.getById(draft.editingId)
                            if (existing != null) {
                                repository.updateTransaction(
                                    existing.copy(
                                        date = draft.dateIso,
                                        type = txType,
                                        benf = draft.benf,
                                        expCat = draft.category,
                                        amountPaisa = amountPaisa,
                                        account = draft.account,
                                        notes = draft.notes
                                    )
                                )
                            }
                        } else {
                            repository.addTransaction(
                                date = draft.dateIso,
                                type = txType,
                                benf = draft.benf,
                                expCat = draft.category,
                                amountPaisa = amountPaisa,
                                account = draft.account,
                                notes = draft.notes
                            )
                        }
                    }
                }
            }.onSuccess {
                if (_selectedMonth.value != "all" && draft.dateIso.length >= 7) {
                    _selectedMonth.value = draft.dateIso.substring(0, 7)
                }
                _quickAddDraft.update { it.copy(isOpen = false, errorMessage = null) }
                onDataMutated()
            }.onFailure { err ->
                _quickAddDraft.update {
                    it.copy(errorMessage = err.message ?: "Failed to save transaction")
                }
            }
        }
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            runCatching {
                repository.softDeleteTransaction(tx.id)
            }.onSuccess {
                onDataMutated()
                val label = tx.benf.ifBlank { tx.expCat }
                _snackbarEvents.emit(
                    SnackbarEvent(
                        message = "Deleted $label",
                        actionLabel = "Undo",
                        onAction = {
                            viewModelScope.launch {
                                repository.restoreTransaction(tx.id)
                                onDataMutated()
                            }
                        }
                    )
                )
            }.onFailure { err ->
                showMessage("Couldn't delete: ${err.message}", isError = true)
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching {
                repository.clearAllData()
            }.onSuccess { count ->
                onDataMutated()
                showMessage("Deleted $count transactions (syncs to paired devices)")
            }.onFailure { err ->
                showMessage("Delete failed: ${err.message}", isError = true)
            }
        }
    }

    fun importLegacyGioBackup() {
        viewModelScope.launch {
            when (val res = migrator.migrateIfNeeded(force = true)) {
                is MigrationResult.Migrated -> {
                    onDataMutated()
                    showMessage("Imported ${res.transactionCount} records from Gio backup")
                }
                is MigrationResult.Skipped -> showMessage("No legacy Gio records found to import")
                is MigrationResult.Failed -> showMessage("Import failed: ${res.error.message}", isError = true)
            }
        }
    }

    suspend fun generateCsv(): String = repository.exportCsv()

    fun toggleMaskBalances() {
        viewModelScope.launch {
            val next = !userPrefs.value.maskBalances
            prefsStore.setMaskBalances(next)
            onDataMutated()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsStore.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setDynamicColor(enabled) }
    }

    fun setOledDark(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setOledDark(enabled) }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setBiometricLock(enabled) }
    }

    fun setHideInRecents(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setHideInRecents(enabled) }
    }

    fun setExcludeTransfersFromInsights(exclude: Boolean) {
        viewModelScope.launch { prefsStore.setExcludeTransfersFromInsights(exclude) }
    }

    fun showMessage(message: String, isError: Boolean = false) {
        _snackbarEvents.tryEmit(SnackbarEvent(message = message, isError = isError))
    }

    fun notifyExternalSyncMutation() {
        onDataMutated()
        showMessage("Received changes from another device")
    }

    private fun oppositeAccount(account: AccountType): AccountType =
        if (account == AccountType.BANK) AccountType.CASH else AccountType.BANK
}
