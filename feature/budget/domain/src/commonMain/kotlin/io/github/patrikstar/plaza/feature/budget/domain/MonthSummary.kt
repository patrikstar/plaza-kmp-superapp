package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.YearMonth

/**
 * One month of the budget: what each category spent against its limit, and the month's expenses.
 *
 * @property categories every category, in the budget's order, spending or not: a limit with nothing spent yet is
 * still worth seeing.
 * @property expenses newest first.
 */
public data class MonthSummary(
    val month: YearMonth,
    val currency: Currency,
    val categories: List<CategorySpending>,
    val expenses: List<BudgetExpense>,
) {
    init {
        require(categories.all { it.spent.currency == currency }) { "Spending must be in the budget currency" }
        require(expenses.all { it.amount.currency == currency }) { "Expenses must be in the budget currency" }
    }

    public val totalSpent: Money get() = categories.fold(Money.zero(currency)) { sum, it -> sum + it.spent }

    /** The sum of the limits that are set; `null` when no category has one. */
    public val totalLimit: Money?
        get() = categories.mapNotNull { it.category.monthlyLimit }.reduceOrNull(Money::plus)
}

/** [spent] by [category] in one month. */
public data class CategorySpending(
    val category: BudgetCategory,
    val spent: Money,
) {
    init {
        require(!spent.isNegative) { "Spending is never negative, was $spent" }
        require(category.monthlyLimit == null || category.monthlyLimit.currency == spent.currency) {
            "Limit and spending in different currencies"
        }
    }

    /** What is left of the limit, negative when over it; `null` without a limit. */
    public val remaining: Money? get() = category.monthlyLimit?.let { it - spent }

    public val isOverLimit: Boolean get() = remaining?.isNegative == true
}

/**
 * Builds a [MonthSummary] from the month's expenses: one [CategorySpending] per category, in [categories]' order.
 * Spending of a category that is not in [categories] is a programming error: expenses can't outlive their category.
 */
public fun monthSummary(
    month: YearMonth,
    currency: Currency,
    categories: List<BudgetCategory>,
    expenses: List<BudgetExpense>,
): MonthSummary {
    val known = categories.mapTo(HashSet()) { it.id }
    require(expenses.all { it.categoryId in known }) { "An expense of an unknown category" }
    val spentByCategory = expenses.groupBy { it.categoryId }
        .mapValues { (_, inCategory) -> inCategory.fold(Money.zero(currency)) { sum, it -> sum + it.amount } }
    return MonthSummary(
        month = month,
        currency = currency,
        categories = categories.map { CategorySpending(it, spentByCategory[it.id] ?: Money.zero(currency)) },
        expenses = expenses.sortedWith(compareByDescending<BudgetExpense> { it.date }.thenByDescending { it.id.value }),
    )
}
