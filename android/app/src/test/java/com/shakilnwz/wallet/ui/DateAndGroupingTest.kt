package com.shakilnwz.wallet.ui

import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import com.shakilnwz.wallet.ui.components.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DateAndGroupingTest {
    @Test
    fun formatsMonthsAndDates() {
        assertEquals("All Time", DateUtils.formatMonthDisplay("all"))
        assertEquals("All Time", DateUtils.formatMonthDisplay(""))
        assertEquals("October 2026", DateUtils.formatMonthDisplay("2026-10"))

        val today = LocalDate.of(2026, 12, 11)
        assertEquals("Today", DateUtils.formatDateDisplay("2026-12-11", today))
        assertEquals("Yesterday", DateUtils.formatDateDisplay("2026-12-10", today))
        assertEquals("02 Oct 2026", DateUtils.formatDateDisplay("2026-10-02", today))
    }

    @Test
    fun resolvesMonthNavigationAcrossGaps() {
        val available = listOf("2026-10", "2026-08")
        val cur = "2026-11"

        val fromNov = DateUtils.resolveMonthNavigation("2026-11", available, cur)
        assertEquals("2026-10", fromNov.prev)
        assertNull(fromNov.next)

        val fromOct = DateUtils.resolveMonthNavigation("2026-10", available, cur)
        assertEquals("2026-08", fromOct.prev)
        assertEquals("2026-11", fromOct.next)

        val fromAll = DateUtils.resolveMonthNavigation("all", available, cur)
        assertNull(fromAll.prev)
        assertNull(fromAll.next)
    }

    @Test
    fun groupsByDateAndExcludesTransfersFromDayNet() {
        val txs = listOf(
            Transaction(
                id = "1", date = "2026-10-05", type = TransactionType.INCOME,
                benf = "Salary", expCat = "Salary", amountPaisa = 1000_00L, account = AccountType.BANK
            ),
            Transaction(
                id = "2", date = "2026-10-05", type = TransactionType.EXPENSE,
                benf = "Coffee", expCat = "Food & Dining", amountPaisa = 250_00L, account = AccountType.CASH
            ),
            Transaction(
                id = "3", date = "2026-10-05", type = TransactionType.EXPENSE,
                benf = "Transfer -> Cash", expCat = "Transfer", amountPaisa = 500_00L,
                account = AccountType.BANK, transferPairId = "pair-1"
            ),
            Transaction(
                id = "4", date = "2026-10-04", type = TransactionType.EXPENSE,
                benf = "Bus", expCat = "Transport", amountPaisa = 50_00L, account = AccountType.CASH
            )
        )

        val groups = DateUtils.groupByDate(txs, excludeTransfers = true)
        assertEquals(2, groups.size)
        assertEquals("2026-10-05", groups[0].date)
        assertEquals(3, groups[0].transactions.size)
        assertEquals(750_00L, groups[0].dayNetPaisa)
        assertEquals("2026-10-04", groups[1].date)
        assertEquals(-50_00L, groups[1].dayNetPaisa)
    }
}
