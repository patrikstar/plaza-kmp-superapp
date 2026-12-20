package io.github.patrikstar.plaza.feature.budget.presentation.month

import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel

/**
 * One month of the budget. [year] and [month] (`1..12`) are formatted by the UI in the user's language.
 * Amounts are formatted and unsigned.
 *
 * @property slices the donut: one per category that spent something, in the categories' order; fractions add up to 1.
 * @property categories categories that spent something or have a limit; the others are only on the categories screen.
 */
public data class MonthUiState(
    val isLoading: Boolean = true,
    val year: Int = 0,
    val month: Int = 0,
    val canGoForward: Boolean = false,
    val totalSpent: String = "",
    val totalLimit: String? = null,
    val isOverTotalLimit: Boolean = false,
    val slices: List<DonutSlice> = emptyList(),
    val categories: List<CategoryRow> = emptyList(),
    val expenses: List<ExpenseRow> = emptyList(),
) {
    val hasNoExpenses: Boolean get() = !isLoading && expenses.isEmpty()
}

/** [fraction] of the month's spending, `0..1`. */
public data class DonutSlice(
    val colorIndex: Int,
    val fraction: Float,
)

/**
 * [progress] is the spent part of the limit, `0..1` (full when over it); `null` without a limit.
 * [remaining] is unsigned: what is left, or by how much it's over when [isOverLimit].
 */
public data class CategoryRow(
    val id: Long,
    val label: CategoryLabel,
    val spent: String,
    val limit: String?,
    val remaining: String?,
    val progress: Float?,
    val isOverLimit: Boolean,
)

/** [day] of the month; [isFromSplit]: imported from a Split group; [isFromBank]: a card payment from Banking. */
public data class ExpenseRow(
    val id: Long,
    val title: String,
    val amount: String,
    val category: CategoryLabel,
    val day: Int,
    val isFromSplit: Boolean,
    val isFromBank: Boolean = false,
)

public sealed interface MonthIntent {
    public data object PreviousMonthClicked : MonthIntent

    /** Ignored on the current month: the future has no spending yet. */
    public data object NextMonthClicked : MonthIntent

    public data object AddExpenseClicked : MonthIntent

    public data class ExpenseClicked(val expenseId: Long) : MonthIntent

    public data object CategoriesClicked : MonthIntent

    public data object ImportFromSplitClicked : MonthIntent

    public data object ImportFromBankClicked : MonthIntent

    public data object BackClicked : MonthIntent
}

public sealed interface MonthEffect
