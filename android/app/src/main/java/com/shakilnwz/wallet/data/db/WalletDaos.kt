package com.shakilnwz.wallet.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class SummaryAggregateRow(
    val totalIncome: Long,
    val totalExpense: Long,
    val bankBalance: Long,
    val cashBalance: Long
)

data class CategoryTotalRow(
    val category: String,
    val amount: Long
)

data class DailyTotalRow(
    val date: String,
    val income: Long,
    val expense: Long
)

data class MonthlyTrendRow(
    val month: String,
    val income: Long,
    val expense: Long
)

data class SyncStatsRow(
    val totalRecords: Int,
    val activeRecords: Int,
    val deletedRecords: Int,
    val lastUpdated: Long
)

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT * FROM transactions
        WHERE deleted_at IS NULL
          AND (:monthPrefix = '' OR date LIKE :monthPrefix)
          AND (:typeFilter = ''
               OR (:typeFilter = 'transfer' AND (transfer_pair_id IS NOT NULL OR exp_cat = 'Transfer'))
               OR (:typeFilter != 'transfer' AND type = :typeFilter))
          AND (:account = '' OR account = :account)
          AND (:category = '' OR exp_cat = :category)
          AND (:searchTerm = ''
               OR benf LIKE :searchPattern ESCAPE '\'
               OR exp_cat LIKE :searchPattern ESCAPE '\'
               OR COALESCE(notes, '') LIKE :searchPattern ESCAPE '\')
        ORDER BY date DESC, created_at DESC
        """
    )
    fun observeTransactions(
        monthPrefix: String,
        typeFilter: String,
        account: String,
        category: String,
        searchTerm: String,
        searchPattern: String
    ): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE deleted_at IS NULL
        ORDER BY date DESC, created_at DESC
        """
    )
    suspend fun getAllActive(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE transfer_pair_id = :pairId")
    suspend fun getByTransferPairId(pairId: String): List<TransactionEntity>

    @Query("SELECT DISTINCT SUBSTR(date, 1, 7) AS ym FROM transactions WHERE deleted_at IS NULL ORDER BY ym DESC")
    fun observeAvailableMonths(): Flow<List<String>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'income' AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer')) THEN amount_paisa ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'expense' AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer')) THEN amount_paisa ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN account = 'Account' THEN (CASE WHEN type = 'income' THEN amount_paisa ELSE -amount_paisa END) ELSE 0 END), 0) AS bankBalance,
            COALESCE(SUM(CASE WHEN account = 'Cash' THEN (CASE WHEN type = 'income' THEN amount_paisa ELSE -amount_paisa END) ELSE 0 END), 0) AS cashBalance
        FROM transactions
        WHERE deleted_at IS NULL
          AND (:monthPrefix = '' OR date LIKE :monthPrefix)
        """
    )
    fun observeAccountSummary(monthPrefix: String, includeTransfers: Int): Flow<SummaryAggregateRow>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'income' AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer')) THEN amount_paisa ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'expense' AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer')) THEN amount_paisa ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN account = 'Account' THEN (CASE WHEN type = 'income' THEN amount_paisa ELSE -amount_paisa END) ELSE 0 END), 0) AS bankBalance,
            COALESCE(SUM(CASE WHEN account = 'Cash' THEN (CASE WHEN type = 'income' THEN amount_paisa ELSE -amount_paisa END) ELSE 0 END), 0) AS cashBalance
        FROM transactions
        WHERE deleted_at IS NULL
        """
    )
    suspend fun getOverallSummarySnapshot(includeTransfers: Int = 1): SummaryAggregateRow

    @Query(
        """
        SELECT exp_cat AS category, SUM(amount_paisa) AS amount
        FROM transactions
        WHERE deleted_at IS NULL
          AND type = :type
          AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer'))
          AND (:monthPrefix = '' OR date LIKE :monthPrefix)
        GROUP BY exp_cat
        ORDER BY amount DESC
        """
    )
    fun observeCategoryTotals(
        type: String,
        monthPrefix: String,
        includeTransfers: Int
    ): Flow<List<CategoryTotalRow>>

    @Query(
        """
        SELECT date AS date,
               COALESCE(SUM(CASE WHEN type = 'income' THEN amount_paisa ELSE 0 END), 0) AS income,
               COALESCE(SUM(CASE WHEN type = 'expense' THEN amount_paisa ELSE 0 END), 0) AS expense
        FROM transactions
        WHERE deleted_at IS NULL
          AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer'))
          AND (:monthPrefix = '' OR date LIKE :monthPrefix)
        GROUP BY date
        ORDER BY date ASC
        """
    )
    fun observeDailyTrend(monthPrefix: String, includeTransfers: Int): Flow<List<DailyTotalRow>>

    @Query(
        """
        SELECT SUBSTR(date, 1, 7) AS month,
               COALESCE(SUM(CASE WHEN type = 'income' THEN amount_paisa ELSE 0 END), 0) AS income,
               COALESCE(SUM(CASE WHEN type = 'expense' THEN amount_paisa ELSE 0 END), 0) AS expense
        FROM transactions
        WHERE deleted_at IS NULL
          AND (:includeTransfers = 1 OR (transfer_pair_id IS NULL AND exp_cat != 'Transfer'))
        GROUP BY SUBSTR(date, 1, 7)
        ORDER BY month ASC
        """
    )
    fun observeMonthlyTrend(includeTransfers: Int): Flow<List<MonthlyTrendRow>>

    @Query(
        """
        SELECT exp_cat
        FROM transactions
        WHERE deleted_at IS NULL AND type = :type AND exp_cat != 'Transfer'
        GROUP BY exp_cat
        ORDER BY COUNT(*) DESC, MAX(updated_at) DESC
        LIMIT 15
        """
    )
    suspend fun getRecentCategories(type: String): List<String>

    @Query(
        """
        SELECT benf
        FROM transactions
        WHERE deleted_at IS NULL AND type = :type AND exp_cat != 'Transfer'
        GROUP BY benf
        ORDER BY COUNT(*) DESC, MAX(updated_at) DESC
        LIMIT 15
        """
    )
    suspend fun getRecentBeneficiaries(type: String): List<String>

    @Query(
        """
        SELECT
            COUNT(*) AS totalRecords,
            COALESCE(SUM(CASE WHEN deleted_at IS NULL THEN 1 ELSE 0 END), 0) AS activeRecords,
            COALESCE(SUM(CASE WHEN deleted_at IS NOT NULL THEN 1 ELSE 0 END), 0) AS deletedRecords,
            COALESCE(MAX(updated_at), 0) AS lastUpdated
        FROM transactions
        """
    )
    fun observeSyncStats(): Flow<SyncStatsRow>

    @Query("SELECT * FROM transactions")
    suspend fun getAllIncludingDeleted(): List<TransactionEntity>

    @Query("SELECT updated_at FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getUpdatedAt(id: String): Long?

    @Query("SELECT transfer_pair_id FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransferPairId(id: String): String?

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromSync(tx: TransactionEntity)

    @Query(
        """
        UPDATE transactions SET
            date = :date,
            type = :type,
            benf = :benf,
            exp_cat = :expCat,
            amount_paisa = :amountPaisa,
            account = :account,
            notes = :notes,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE id = :id AND deleted_at IS NULL
        """
    )
    suspend fun updateFields(
        id: String,
        date: String,
        type: String,
        benf: String,
        expCat: String,
        amountPaisa: Long,
        account: String,
        notes: String,
        now: Long
    )

    @Query(
        """
        UPDATE transactions SET
            deleted_at = :now,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE id = :id
        """
    )
    suspend fun softDelete(id: String, now: Long)

    @Query(
        """
        UPDATE transactions SET
            deleted_at = :now,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE transfer_pair_id = :pairId
        """
    )
    suspend fun softDeleteByTransferPair(pairId: String, now: Long)

    @Query(
        """
        UPDATE transactions SET
            deleted_at = NULL,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE id = :id AND deleted_at IS NOT NULL
        """
    )
    suspend fun restore(id: String, now: Long)

    @Query(
        """
        UPDATE transactions SET
            deleted_at = NULL,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE transfer_pair_id = :pairId AND deleted_at IS NOT NULL
        """
    )
    suspend fun restoreByTransferPair(pairId: String, now: Long)

    @Query(
        """
        UPDATE transactions SET
            deleted_at = :now,
            updated_at = MAX(:now, updated_at + 1),
            version = version + 1
        WHERE deleted_at IS NULL
        """
    )
    suspend fun clearAllActive(now: Long): Int
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(entity: MetaEntity)
}
