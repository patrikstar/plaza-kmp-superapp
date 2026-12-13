package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money

public data class ExpenseId(val value: String)

/**
 * Something one member paid for the group. How it is split (equally, by shares) arrives with "Add expense";
 * until then the server-computed balances in [Group.myBalance] are the only numbers derived from expenses (ADR-002).
 *
 * @property amount the full amount paid, always positive, in the group's currency.
 */
public data class Expense(
    val id: ExpenseId,
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
) {
    init {
        require(amount.isPositive) { "Expense amount must be positive, was $amount" }
    }
}
