package com.shakilnwz.wallet.ui.components

import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MonthNavTargets(
    val prev: String?,
    val next: String?,
    val navigableMonths: List<String>
)

data class DayGroup(
    val date: String,
    val dayNetPaisa: Long,
    val transactions: List<Transaction>
)

object DateUtils {
    private val displayDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val displayMonthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val shortMonthFmt = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH)
    private val yearMonthFmt = DateTimeFormatter.ofPattern("yyyy-MM", Locale.ENGLISH)

    fun todayIso(today: LocalDate = LocalDate.now()): String = today.toString()

    fun currentMonthIso(today: LocalDate = LocalDate.now()): String =
        YearMonth.from(today).format(yearMonthFmt)

    fun formatDateDisplay(iso: String, today: LocalDate = LocalDate.now()): String {
        if (iso.isBlank()) return ""
        val parsed = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return iso
        return when (parsed) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> parsed.format(displayDateFmt)
        }
    }

    fun formatMonthDisplay(month: String): String {
        if (month.isBlank() || month.equals("all", ignoreCase = true)) {
            return "All Time"
        }
        val ym = runCatching { YearMonth.parse(month, yearMonthFmt) }.getOrNull() ?: return month
        return ym.format(displayMonthFmt)
    }

    fun formatShortMonth(month: String): String {
        val ym = runCatching { YearMonth.parse(month, yearMonthFmt) }.getOrNull() ?: return month
        return ym.format(shortMonthFmt)
    }

    fun navigableMonths(
        availableMonths: List<String>,
        currentMonth: String = currentMonthIso()
    ): List<String> {
        val set = LinkedHashSet<String>()
        availableMonths.forEach { m ->
            if (m.isNotBlank() && !m.equals("all", ignoreCase = true)) {
                set += m
            }
        }
        if (currentMonth.isNotBlank() && !currentMonth.equals("all", ignoreCase = true)) {
            set += currentMonth
        }
        return set.sortedDescending()
    }

    fun resolveMonthNavigation(
        selectedMonth: String,
        availableMonths: List<String>,
        currentMonth: String = currentMonthIso()
    ): MonthNavTargets {
        val nav = navigableMonths(availableMonths, currentMonth)
        if (selectedMonth.isBlank() || selectedMonth.equals("all", ignoreCase = true)) {
            return MonthNavTargets(prev = null, next = null, navigableMonths = nav)
        }
        val prev = nav.firstOrNull { it < selectedMonth }
        val next = nav.lastOrNull { it > selectedMonth }
        return MonthNavTargets(prev = prev, next = next, navigableMonths = nav)
    }

    fun groupByDate(
        transactions: List<Transaction>,
        excludeTransfers: Boolean = true
    ): List<DayGroup> {
        if (transactions.isEmpty()) return emptyList()
        val groups = ArrayList<DayGroup>()
        var currentDate = ""
        var currentList = ArrayList<Transaction>()
        var currentNet = 0L

        for (tx in transactions) {
            if (tx.date != currentDate) {
                if (currentList.isNotEmpty()) {
                    groups += DayGroup(currentDate, currentNet, currentList)
                }
                currentDate = tx.date
                currentList = ArrayList()
                currentNet = 0L
            }
            currentList += tx
            if (!excludeTransfers || !tx.isTransfer) {
                currentNet += if (tx.type == TransactionType.INCOME) tx.amountPaisa else -tx.amountPaisa
            }
        }
        if (currentList.isNotEmpty()) {
            groups += DayGroup(currentDate, currentNet, currentList)
        }
        return groups
    }
}
