package com.shakilnwz.wallet.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class TransactionType(val wireValue: String, val displayName: String) {
    EXPENSE("expense", "Expense"),
    INCOME("income", "Income");

    companion object {
        fun fromWire(value: String): TransactionType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: EXPENSE
    }
}

enum class AccountType(val wireValue: String, val displayName: String) {
    // Wire value MUST remain "Account" for Go/Gio SQLite and /sync/v2 compatibility.
    BANK("Account", "Bank / MFS"),
    CASH("Cash", "Cash");

    companion object {
        fun fromWire(value: String): AccountType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: BANK
    }
}

data class Transaction(
    val id: String = "",
    val date: String, // YYYY-MM-DD
    val type: TransactionType,
    val benf: String,
    val expCat: String,
    val amountPaisa: Long,
    val account: AccountType,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val deviceId: String = "",
    val version: Int = 1,
    val transferPairId: String? = null
) {
    val isTransfer: Boolean
        get() = transferPairId != null || expCat == Categories.TRANSFER_CATEGORY
}

data class AccountSummary(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val totalBalance: Long = 0L,
    val bankBalance: Long = 0L,
    val cashBalance: Long = 0L,
    val needBalancing: Long = 0L,
    val isBalanced: Boolean = true
)

data class CategoryBreakdown(
    val category: String,
    val amount: Long,
    val percentage: Double
)

data class MonthlySummary(
    val month: String, // YYYY-MM or "all"
    val income: Long = 0L,
    val expense: Long = 0L,
    val balance: Long = 0L,
    val categories: List<CategoryBreakdown> = emptyList(),
    val incomeCategories: List<CategoryBreakdown> = emptyList()
)

data class DailyTotal(
    val date: String,
    val income: Long,
    val expense: Long
)

data class MonthlyTrend(
    val month: String,
    val income: Long,
    val expense: Long
)

data class SyncStats(
    val deviceId: String = "",
    val totalRecords: Int = 0,
    val activeRecords: Int = 0,
    val deletedRecords: Int = 0,
    val lastUpdated: Long = 0L
)

data class MergeResult(
    val inserted: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0
)

data class TwoWaySyncResult(
    val pulledInserted: Int,
    val pulledUpdated: Int,
    val pushedInserted: Int,
    val pushedUpdated: Int
)

data class QueryFilter(
    val month: String = "", // YYYY-MM, "all", or ""
    val type: String = "",  // "income", "expense", "transfer", or ""
    val account: String = "", // "Account", "Cash", or ""
    val category: String = "",
    val search: String = ""
)

@Serializable
data class SyncTransactionDto(
    @SerialName("id") val id: String,
    @SerialName("date") val date: String,
    @SerialName("type") val type: String,
    @SerialName("benf") val benf: String,
    @SerialName("exp_cat") val expCat: String,
    @SerialName("amount_paisa") val amountPaisa: Long,
    @SerialName("account") val account: String,
    @SerialName("notes") val notes: String = "",
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
    @SerialName("device_id") val deviceId: String,
    @SerialName("version") val version: Int
)

@Serializable
data class SyncPackageDto(
    @SerialName("device_id") val deviceId: String,
    @SerialName("timestamp") val timestamp: Long,
    @SerialName("records") val records: List<SyncTransactionDto>? = emptyList()
)

@Serializable
data class PingResponseDto(
    @SerialName("device_id") val deviceId: String,
    @SerialName("status") val status: String,
    @SerialName("timestamp") val timestamp: Long
)

@Serializable
data class MergeResponseDto(
    @SerialName("inserted") val inserted: Int,
    @SerialName("updated") val updated: Int,
    @SerialName("skipped") val skipped: Int
)
