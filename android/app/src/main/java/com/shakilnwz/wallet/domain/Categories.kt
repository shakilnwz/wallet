package com.shakilnwz.wallet.domain

object Categories {
    const val TRANSFER_CATEGORY = "Transfer"

    val defaultExpenseCategories: List<String> = listOf(
        "Food & Dining",
        "Housing & Rent",
        "Internet",
        "Utilities",
        "Groceries",
        "Transport",
        "Healthcare",
        "Shopping",
        "Personal",
        "Other"
    )

    val defaultIncomeCategories: List<String> = listOf(
        "Salary",
        "Carry Forward",
        "Freelance",
        "Investments",
        "Bonus",
        "Gift",
        "Other"
    )

    fun defaultsFor(type: TransactionType): List<String> = when (type) {
        TransactionType.INCOME -> defaultIncomeCategories
        TransactionType.EXPENSE -> defaultExpenseCategories
    }
}
