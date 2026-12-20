package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate

public data class BudgetExpenseId(val value: Long)

/**
 * Money spent, in the budget's currency.
 *
 * @property fromSplit set when it came from a Split group (ADR-026): the same Split expense is never imported twice.
 * @property fromBank the id of the card payment it came from (ADR-029), imported once too.
 */
public data class BudgetExpense(
    val id: BudgetExpenseId,
    val categoryId: CategoryId,
    val title: String,
    val amount: Money,
    val date: LocalDate,
    val fromSplit: SplitExpenseRef? = null,
    val fromBank: String? = null,
)

/** A Split expense by its ids in Split. */
public data class SplitExpenseRef(val groupId: String, val expenseId: String)

/** An expense as the user entered it, to add or to replace an existing one. */
public data class BudgetExpenseDraft(
    val categoryId: CategoryId,
    val title: String,
    val amount: Money,
    val date: LocalDate,
) {
    init {
        require(title.isNotBlank()) { "An expense needs a title" }
        require(amount.isPositive) { "An expense is positive, was $amount" }
    }
}
