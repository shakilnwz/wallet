package com.shakilnwz.wallet.data

import androidx.room.Room
import com.shakilnwz.wallet.data.db.WalletDatabase
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Categories
import com.shakilnwz.wallet.domain.QueryFilter
import com.shakilnwz.wallet.domain.SyncPackageDto
import com.shakilnwz.wallet.domain.SyncTransactionDto
import com.shakilnwz.wallet.domain.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WalletRepositoryTest {
    private lateinit var db: WalletDatabase
    private lateinit var peerDb: WalletDatabase
    private lateinit var repo: WalletRepository
    private lateinit var peerRepo: WalletRepository

    @Before
    fun setup() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, WalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        peerDb = Room.inMemoryDatabaseBuilder(context, WalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WalletRepository(db)
        peerRepo = WalletRepository(peerDb)
    }

    @After
    fun teardown() {
        db.close()
        peerDb.close()
    }

    @Test
    fun crudExactPaisaAndBalancing() = runTest {
        val devId = repo.getDeviceId()
        assertTrue(devId.isNotBlank())

        val salary = repo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.INCOME,
            benf = "Employer",
            expCat = "Salary",
            amountPaisa = 50000_00L,
            account = AccountType.BANK,
            notes = "October salary"
        )
        repo.addTransaction(
            date = "2026-10-02",
            type = TransactionType.EXPENSE,
            benf = "Landlord",
            expCat = "Housing & Rent",
            amountPaisa = 15000_00L,
            account = AccountType.BANK
        )
        val food = repo.addTransaction(
            date = "2026-10-03",
            type = TransactionType.EXPENSE,
            benf = "Bazaar",
            expCat = "Food & Dining",
            amountPaisa = 5000_00L,
            account = AccountType.CASH
        )

        val summary = repo.observeAccountSummary("2026-10").first()
        assertEquals(50000_00L, summary.totalIncome)
        assertEquals(20000_00L, summary.totalExpense)
        assertEquals(30000_00L, summary.totalBalance)
        assertEquals(35000_00L, summary.bankBalance)
        assertEquals(-5000_00L, summary.cashBalance)
        assertTrue(summary.isBalanced)

        repo.updateTransaction(
            salary.copy(
                amountPaisa = 55000_00L,
                benf = "Employer (Bonus)"
            )
        )
        val updatedSalary = repo.getById(salary.id)
        assertNotNull(updatedSalary)
        assertEquals(55000_00L, updatedSalary!!.amountPaisa)
        assertEquals(2, updatedSalary.version)

        repo.softDeleteTransaction(food.id)
        val afterDel = repo.observeAccountSummary("2026-10").first()
        assertEquals(15000_00L, afterDel.totalExpense)

        repo.restoreTransaction(food.id)
        val afterRestore = repo.observeAccountSummary("2026-10").first()
        assertEquals(20000_00L, afterRestore.totalExpense)
    }

    @Test
    fun transfersUpdateAccountsAndKeepNetBalanceInvariant() = runTest {
        repo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.INCOME,
            benf = "Salary",
            expCat = "Salary",
            amountPaisa = 20000_00L,
            account = AccountType.BANK
        )

        val (outLeg, inLeg) = repo.addTransfer(
            fromAccount = AccountType.BANK,
            toAccount = AccountType.CASH,
            amountPaisa = 5000_00L,
            date = "2026-10-02",
            notes = "ATM withdrawal"
        )
        assertNotNull(outLeg.transferPairId)
        assertEquals(outLeg.transferPairId, inLeg.transferPairId)
        assertEquals(Categories.TRANSFER_CATEGORY, outLeg.expCat)

        // Insights summary with excludeTransfers = true keeps real income/expense clean
        val excluded = repo.observeAccountSummary("2026-10", excludeTransfers = true).first()
        assertEquals(20000_00L, excluded.totalIncome)
        assertEquals(0L, excluded.totalExpense)
        assertEquals(20000_00L, excluded.totalBalance)
        assertEquals(15000_00L, excluded.bankBalance)
        assertEquals(5000_00L, excluded.cashBalance)
        assertTrue(excluded.isBalanced)

        // Category breakdown excludes Transfer when excludeTransfers = true
        val monthlyExcluded = repo.observeMonthlySummary("2026-10", excludeTransfers = true).first()
        assertTrue(monthlyExcluded.categories.isEmpty())
        assertEquals(1, monthlyExcluded.incomeCategories.size)

        // Deleting one leg deletes both legs; restoring restores both legs
        repo.softDeleteTransaction(outLeg.id)
        val afterDel = repo.observeOverallSummary().first()
        assertEquals(20000_00L, afterDel.bankBalance)
        assertEquals(0L, afterDel.cashBalance)

        repo.restoreTransaction(inLeg.id)
        val afterRestore = repo.observeOverallSummary().first()
        assertEquals(15000_00L, afterRestore.bankBalance)
        assertEquals(5000_00L, afterRestore.cashBalance)
    }

    @Test
    fun filteringSearchAndTrendsWork() = runTest {
        repo.addTransaction(
            date = "2026-09-15",
            type = TransactionType.EXPENSE,
            benf = "Rent",
            expCat = "Housing & Rent",
            amountPaisa = 1000_00L,
            account = AccountType.BANK
        )
        repo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.EXPENSE,
            benf = "100% Organic Store",
            expCat = "Groceries",
            amountPaisa = 300_00L,
            account = AccountType.CASH
        )
        repo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.INCOME,
            benf = "Client",
            expCat = "Freelance",
            amountPaisa = 1200_00L,
            account = AccountType.BANK
        )

        val percentMatches = repo.observeTransactions(QueryFilter(search = "100%")).first()
        assertEquals(1, percentMatches.size)
        assertEquals("Groceries", percentMatches[0].expCat)

        val months = repo.observeAvailableMonths().first()
        assertEquals(listOf("2026-10", "2026-09"), months)

        val daily = repo.observeDailyTrend("2026-10").first()
        assertEquals(1, daily.size)
        assertEquals("2026-10-01", daily[0].date)
        assertEquals(1200_00L, daily[0].income)
        assertEquals(300_00L, daily[0].expense)

        val monthly = repo.observeMonthlyTrend().first()
        assertEquals(2, monthly.size)
        assertEquals("2026-09", monthly[0].month)
        assertEquals("2026-10", monthly[1].month)
    }

    @Test
    fun syncLwwTombstonesAndClearAllPropagate() = runTest {
        val tx = repo.addTransaction(
            date = "2026-10-05",
            type = TransactionType.EXPENSE,
            benf = "Coffee",
            expCat = "Food & Dining",
            amountPaisa = 250_00L,
            account = AccountType.CASH
        )

        val pkg1 = repo.exportSyncPackage()
        val m1 = peerRepo.importAndMergeSyncPackage(pkg1)
        assertEquals(1, m1.inserted)
        assertEquals(0, m1.updated)

        // Repeat import skips identical records
        val m2 = peerRepo.importAndMergeSyncPackage(pkg1)
        assertEquals(1, m2.skipped)

        // Older remote record is skipped
        val stalePkg = SyncPackageDto(
            deviceId = "stale-peer",
            timestamp = tx.updatedAt,
            records = listOf(
                SyncTransactionDto(
                    id = tx.id,
                    date = tx.date,
                    type = "expense",
                    benf = "Stale Name",
                    expCat = "Other",
                    amountPaisa = 999_00L,
                    account = "Cash",
                    notes = "",
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt - 10,
                    deletedAt = null,
                    deviceId = "stale-peer",
                    version = 99
                )
            )
        )
        val mStale = peerRepo.importAndMergeSyncPackage(stalePkg)
        assertEquals(1, mStale.skipped)
        assertEquals("Coffee", peerRepo.getById(tx.id)?.benf)

        // ClearAllData tombstones everything and propagates to peer
        val cleared = repo.clearAllData()
        assertEquals(1, cleared)
        assertEquals(0, repo.clearAllData())

        val clearPkg = repo.exportSyncPackage()
        val mClear = peerRepo.importAndMergeSyncPackage(clearPkg)
        assertEquals(1, mClear.updated)
        assertTrue(peerRepo.observeTransactions().first().isEmpty())
        val stats = peerRepo.observeSyncStats().first()
        assertEquals(1, stats.deletedRecords)
        assertEquals(0, stats.activeRecords)

        // Restore beats tombstone on peer
        repo.restoreTransaction(tx.id)
        peerRepo.importAndMergeSyncPackage(repo.exportSyncPackage())
        assertEquals(1, peerRepo.observeTransactions().first().size)
        assertFalse(peerRepo.observeTransactions().first().isEmpty())
    }

    @Test
    fun exportCsvEscapesQuotesCommasAndNewlines() = runTest {
        repo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.EXPENSE,
            benf = """Cafe "Noor", Ltd""",
            expCat = "Food & Dining",
            amountPaisa = 125050L,
            account = AccountType.CASH,
            notes = "Line 1\nLine 2"
        )
        val csv = repo.exportCsv()
        assertTrue(csv.startsWith("id,date,type,beneficiary,category,amount,account,notes\n"))
        assertTrue(csv.contains(""""Cafe ""Noor"", Ltd""""))
        assertTrue(csv.contains(",1250.50,Cash,"))
        assertTrue(csv.contains("\"Line 1\nLine 2\""))
    }
}
