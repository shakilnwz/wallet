package com.shakilnwz.wallet.data

import androidx.room.withTransaction
import com.shakilnwz.wallet.data.db.CategoryTotalRow
import com.shakilnwz.wallet.data.db.MetaEntity
import com.shakilnwz.wallet.data.db.SummaryAggregateRow
import com.shakilnwz.wallet.data.db.TransactionEntity
import com.shakilnwz.wallet.data.db.WalletDatabase
import com.shakilnwz.wallet.data.db.toDomain
import com.shakilnwz.wallet.data.db.toEntity
import com.shakilnwz.wallet.data.db.toSyncDto
import com.shakilnwz.wallet.data.migration.GioLegacyMigrator
import com.shakilnwz.wallet.data.migration.MigrationResult
import com.shakilnwz.wallet.domain.AccountSummary
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Categories
import com.shakilnwz.wallet.domain.CategoryBreakdown
import com.shakilnwz.wallet.domain.DailyTotal
import com.shakilnwz.wallet.domain.MergeResult
import com.shakilnwz.wallet.domain.Money
import com.shakilnwz.wallet.domain.MonthlySummary
import com.shakilnwz.wallet.domain.MonthlyTrend
import com.shakilnwz.wallet.domain.QueryFilter
import com.shakilnwz.wallet.domain.SyncPackageDto
import com.shakilnwz.wallet.domain.SyncStats
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlin.math.round

class WalletRepository(
    private val database: WalletDatabase,
    private val migrator: GioLegacyMigrator? = null
) {
    private val txDao = database.transactionDao()
    private val metaDao = database.metaDao()
    private val initMutex = Mutex()
    private var initialized = false
    private var cachedDeviceId: String? = null

    suspend fun ensureInitialized(): MigrationResult? {
        initMutex.withLock {
            if (initialized) return null
            val migrationResult = migrator?.migrateIfNeeded()
            cachedDeviceId = loadOrCreateDeviceId()
            initialized = true
            return migrationResult
        }
    }

    suspend fun getDeviceId(): String {
        cachedDeviceId?.let { return it }
        ensureInitialized()
        return cachedDeviceId ?: initMutex.withLock {
            loadOrCreateDeviceId().also { cachedDeviceId = it }
        }
    }

    private suspend fun loadOrCreateDeviceId(): String {
        val existing = metaDao.get(META_DEVICE_ID)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        metaDao.set(MetaEntity(META_DEVICE_ID, generated))
        return generated
    }

    suspend fun getMeta(key: String): String? {
        ensureInitialized()
        return metaDao.get(key)
    }

    suspend fun setMeta(key: String, value: String) {
        ensureInitialized()
        metaDao.set(MetaEntity(key, value))
    }

    fun observeTransactions(filter: QueryFilter = QueryFilter()): Flow<List<Transaction>> {
        val monthPrefix = monthPrefixFor(filter.month)
        val typeFilter = when {
            filter.type.isBlank() || filter.type.equals("all", ignoreCase = true) -> ""
            else -> filter.type.lowercase()
        }
        val accountFilter = when {
            filter.account.isBlank() || filter.account.equals("all", ignoreCase = true) -> ""
            else -> filter.account
        }
        val categoryFilter = filter.category.trim()
        val searchTerm = filter.search.trim()
        val searchPattern = if (searchTerm.isEmpty()) "" else "%${escapeLike(searchTerm)}%"

        return txDao.observeTransactions(
            monthPrefix = monthPrefix,
            typeFilter = typeFilter,
            account = accountFilter,
            category = categoryFilter,
            searchTerm = searchTerm,
            searchPattern = searchPattern
        ).map { list -> list.map { it.toDomain() } }
    }

    fun observeAvailableMonths(): Flow<List<String>> = txDao.observeAvailableMonths()

    fun observeAccountSummary(
        month: String,
        excludeTransfers: Boolean = true
    ): Flow<AccountSummary> {
        val prefix = monthPrefixFor(month)
        val includeFlag = if (excludeTransfers) 0 else 1
        return txDao.observeAccountSummary(prefix, includeFlag).map { it.toAccountSummary() }
    }

    fun observeOverallSummary(excludeTransfers: Boolean = true): Flow<AccountSummary> =
        observeAccountSummary("", excludeTransfers)

    fun observeMonthlySummary(
        month: String,
        excludeTransfers: Boolean = true
    ): Flow<MonthlySummary> {
        val prefix = monthPrefixFor(month)
        val includeFlag = if (excludeTransfers) 0 else 1
        val normalizedMonth = if (month.isBlank()) "all" else month

        return combine(
            txDao.observeAccountSummary(prefix, includeFlag),
            txDao.observeCategoryTotals(TransactionType.EXPENSE.wireValue, prefix, includeFlag),
            txDao.observeCategoryTotals(TransactionType.INCOME.wireValue, prefix, includeFlag)
        ) { acc, expCats, incCats ->
            val net = acc.totalIncome - acc.totalExpense
            MonthlySummary(
                month = normalizedMonth,
                income = acc.totalIncome,
                expense = acc.totalExpense,
                balance = net,
                categories = toBreakdown(expCats, acc.totalExpense),
                incomeCategories = toBreakdown(incCats, acc.totalIncome)
            )
        }
    }

    fun observeDailyTrend(
        month: String,
        excludeTransfers: Boolean = true
    ): Flow<List<DailyTotal>> {
        val prefix = monthPrefixFor(month)
        val includeFlag = if (excludeTransfers) 0 else 1
        return txDao.observeDailyTrend(prefix, includeFlag).map { rows ->
            rows.map { DailyTotal(date = it.date, income = it.income, expense = it.expense) }
        }
    }

    fun observeMonthlyTrend(excludeTransfers: Boolean = true): Flow<List<MonthlyTrend>> {
        val includeFlag = if (excludeTransfers) 0 else 1
        return txDao.observeMonthlyTrend(includeFlag).map { rows ->
            rows.map { MonthlyTrend(month = it.month, income = it.income, expense = it.expense) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSyncStats(): Flow<SyncStats> =
        flow { emit(getDeviceId()) }.flatMapLatest { devId ->
            txDao.observeSyncStats().map { row ->
                SyncStats(
                    deviceId = devId,
                    totalRecords = row.totalRecords,
                    activeRecords = row.activeRecords,
                    deletedRecords = row.deletedRecords,
                    lastUpdated = row.lastUpdated
                )
            }
        }

    suspend fun getById(id: String): Transaction? = txDao.getById(id)?.toDomain()

    suspend fun getTransferCounterpart(tx: Transaction): Transaction? {
        val pairId = tx.transferPairId ?: return null
        return txDao.getByTransferPairId(pairId)
            .firstOrNull { it.id != tx.id && it.deletedAt == null }
            ?.toDomain()
    }

    suspend fun recentCategories(type: TransactionType): List<String> {
        val used = txDao.getRecentCategories(type.wireValue)
        val merged = used.toMutableList()
        for (def in Categories.defaultsFor(type)) {
            if (!merged.contains(def)) {
                merged += def
            }
        }
        return merged
    }

    suspend fun recentBeneficiaries(type: TransactionType): List<String> =
        txDao.getRecentBeneficiaries(type.wireValue)

    suspend fun addTransaction(
        date: String,
        type: TransactionType,
        benf: String,
        expCat: String,
        amountPaisa: Long,
        account: AccountType,
        notes: String = ""
    ): Transaction {
        require(amountPaisa > 0L) { "Amount must be greater than zero" }
        val devId = getDeviceId()
        val now = System.currentTimeMillis()
        val cleanCat = expCat.trim().ifEmpty { "Other" }
        val cleanBenf = benf.trim().ifEmpty { cleanCat }
        val entity = TransactionEntity(
            id = UUID.randomUUID().toString(),
            date = date,
            type = type.wireValue,
            benf = cleanBenf,
            expCat = cleanCat,
            amountPaisa = amountPaisa,
            account = account.wireValue,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            deviceId = devId,
            version = 1,
            transferPairId = null
        )
        txDao.insert(entity)
        return entity.toDomain()
    }

    suspend fun updateTransaction(tx: Transaction) {
        require(tx.id.isNotBlank()) { "Transaction ID is required for update" }
        require(tx.amountPaisa > 0L) { "Amount must be greater than zero" }
        ensureInitialized()
        val cleanCat = tx.expCat.trim().ifEmpty { "Other" }
        val cleanBenf = tx.benf.trim().ifEmpty { cleanCat }
        txDao.updateFields(
            id = tx.id,
            date = tx.date,
            type = tx.type.wireValue,
            benf = cleanBenf,
            expCat = cleanCat,
            amountPaisa = tx.amountPaisa,
            account = tx.account.wireValue,
            notes = tx.notes.trim(),
            now = System.currentTimeMillis()
        )
    }

    /**
     * Atomically creates a Bank <-> Cash transfer as a paired expense + income transaction
     * so account holdings update accurately, total net balance stays invariant, and
     * Go desktop /sync/v2 stays 100% compatible.
     */
    suspend fun addTransfer(
        fromAccount: AccountType,
        toAccount: AccountType,
        amountPaisa: Long,
        date: String,
        notes: String = ""
    ): Pair<Transaction, Transaction> {
        require(fromAccount != toAccount) { "Source and destination accounts must differ" }
        require(amountPaisa > 0L) { "Transfer amount must be greater than zero" }

        val devId = getDeviceId()
        val now = System.currentTimeMillis()
        val pairId = UUID.randomUUID().toString()
        val cleanNotes = notes.trim()

        val outEntity = TransactionEntity(
            id = UUID.randomUUID().toString(),
            date = date,
            type = TransactionType.EXPENSE.wireValue,
            benf = "Transfer -> ${toAccount.displayName}",
            expCat = Categories.TRANSFER_CATEGORY,
            amountPaisa = amountPaisa,
            account = fromAccount.wireValue,
            notes = cleanNotes,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            deviceId = devId,
            version = 1,
            transferPairId = pairId
        )

        val inEntity = TransactionEntity(
            id = UUID.randomUUID().toString(),
            date = date,
            type = TransactionType.INCOME.wireValue,
            benf = "Transfer <- ${fromAccount.displayName}",
            expCat = Categories.TRANSFER_CATEGORY,
            amountPaisa = amountPaisa,
            account = toAccount.wireValue,
            notes = cleanNotes,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            deviceId = devId,
            version = 1,
            transferPairId = pairId
        )

        database.withTransaction {
            txDao.insertAll(listOf(outEntity, inEntity))
        }
        return outEntity.toDomain() to inEntity.toDomain()
    }

    suspend fun updateTransfer(
        pairId: String,
        fromAccount: AccountType,
        toAccount: AccountType,
        amountPaisa: Long,
        date: String,
        notes: String = ""
    ) {
        require(fromAccount != toAccount) { "Source and destination accounts must differ" }
        require(amountPaisa > 0L) { "Transfer amount must be greater than zero" }
        ensureInitialized()
        val now = System.currentTimeMillis()
        val cleanNotes = notes.trim()

        database.withTransaction {
            val legs = txDao.getByTransferPairId(pairId).filter { it.deletedAt == null }
            val outLeg = legs.firstOrNull { it.type == TransactionType.EXPENSE.wireValue }
            val inLeg = legs.firstOrNull { it.type == TransactionType.INCOME.wireValue }
            if (outLeg != null) {
                txDao.updateFields(
                    id = outLeg.id,
                    date = date,
                    type = TransactionType.EXPENSE.wireValue,
                    benf = "Transfer -> ${toAccount.displayName}",
                    expCat = Categories.TRANSFER_CATEGORY,
                    amountPaisa = amountPaisa,
                    account = fromAccount.wireValue,
                    notes = cleanNotes,
                    now = now
                )
            }
            if (inLeg != null) {
                txDao.updateFields(
                    id = inLeg.id,
                    date = date,
                    type = TransactionType.INCOME.wireValue,
                    benf = "Transfer <- ${fromAccount.displayName}",
                    expCat = Categories.TRANSFER_CATEGORY,
                    amountPaisa = amountPaisa,
                    account = toAccount.wireValue,
                    notes = cleanNotes,
                    now = now
                )
            }
        }
    }

    suspend fun softDeleteTransaction(id: String) {
        ensureInitialized()
        val now = System.currentTimeMillis()
        database.withTransaction {
            val pairId = txDao.getTransferPairId(id)
            if (pairId != null) {
                txDao.softDeleteByTransferPair(pairId, now)
            } else {
                txDao.softDelete(id, now)
            }
        }
    }

    suspend fun restoreTransaction(id: String) {
        ensureInitialized()
        val now = System.currentTimeMillis()
        database.withTransaction {
            val pairId = txDao.getTransferPairId(id)
            if (pairId != null) {
                txDao.restoreByTransferPair(pairId, now)
            } else {
                txDao.restore(id, now)
            }
        }
    }

    suspend fun clearAllData(): Int {
        ensureInitialized()
        return txDao.clearAllActive(System.currentTimeMillis())
    }

    suspend fun exportSyncPackage(): SyncPackageDto {
        val devId = getDeviceId()
        val records = txDao.getAllIncludingDeleted().map { it.toSyncDto() }
        return SyncPackageDto(
            deviceId = devId,
            timestamp = System.currentTimeMillis(),
            records = records
        )
    }

    suspend fun importAndMergeSyncPackage(pkg: SyncPackageDto): MergeResult {
        ensureInitialized()
        var inserted = 0
        var updated = 0
        var skipped = 0

        database.withTransaction {
            for (remote in pkg.records.orEmpty()) {
                val existing = txDao.getById(remote.id)
                if (existing == null) {
                    txDao.upsertFromSync(remote.toEntity())
                    inserted++
                } else if (remote.updatedAt > existing.updatedAt) {
                    txDao.upsertFromSync(remote.toEntity(existingTransferPairId = existing.transferPairId))
                    updated++
                } else {
                    skipped++
                }
            }
        }

        return MergeResult(inserted = inserted, updated = updated, skipped = skipped)
    }

    suspend fun exportCsv(): String {
        ensureInitialized()
        val rows = txDao.getAllActive()
        val sb = StringBuilder()
        sb.append("id,date,type,beneficiary,category,amount,account,notes\n")
        for (row in rows) {
            val fields = listOf(
                row.id,
                row.date,
                row.type,
                row.benf,
                row.expCat,
                Money.formatDecimal(row.amountPaisa),
                row.account,
                row.notes ?: ""
            )
            sb.append(fields.joinToString(",") { escapeCsvField(it) })
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun SummaryAggregateRow.toAccountSummary(): AccountSummary {
        val totalBalance = totalIncome - totalExpense
        val diff = totalBalance - (bankBalance + cashBalance)
        return AccountSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            totalBalance = totalBalance,
            bankBalance = bankBalance,
            cashBalance = cashBalance,
            needBalancing = diff,
            isBalanced = diff == 0L
        )
    }

    private fun toBreakdown(rows: List<CategoryTotalRow>, total: Long): List<CategoryBreakdown> =
        rows.map { row ->
            val pct = if (total > 0L) {
                round(row.amount.toDouble() / total.toDouble() * 1000.0) / 10.0
            } else {
                0.0
            }
            CategoryBreakdown(
                category = row.category,
                amount = row.amount,
                percentage = pct
            )
        }

    private fun monthPrefixFor(month: String): String =
        if (month.isBlank() || month.equals("all", ignoreCase = true)) "" else "$month%"

    private fun escapeLike(term: String): String =
        term
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    companion object {
        const val META_DEVICE_ID = "device_id"
        const val META_LAST_PEER = "last_peer_addr"
    }
}
