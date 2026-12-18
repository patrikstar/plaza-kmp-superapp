package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

public data class ExpenseId(val value: String)

/**
 * Something one member paid for the group, shared as [split] says (ADR-019).
 *
 * @property amount the full amount paid, always positive, in the group's currency.
 * @property paidBy may or may not be one of the participants.
 */
public data class Expense(
    val id: ExpenseId,
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val split: Split,
) {
    init {
        requireValidExpense(amount, split)
    }

    /** Who shares the cost, in the split's order. */
    val participants: List<MemberId> get() = split.participants

    /** What each participant owes for this expense, in participant order. Sums to [amount] exactly. */
    public fun shares(me: MemberId): Map<MemberId, Money> = split.shares(amount, paidBy, me)

    /** [member]'s share goes to the other participants ([MemberRemoval.RedistributeShares]). */
    public fun withoutParticipant(member: MemberId, me: MemberId): Expense = copy(split = split.without(member, me))
}

/**
 * An expense as the user entered it, to add or to replace an existing one: no id (the repository keeps or assigns
 * it, later the server). Same rules as [Expense].
 */
public data class ExpenseDraft(
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val split: Split,
) {
    init {
        require(title.isNotBlank()) { "An expense needs a title" }
        requireValidExpense(amount, split)
    }
}

private fun requireValidExpense(amount: Money, split: Split) {
    require(amount.isPositive) { "Expense amount must be positive, was $amount" }
    if (split is Split.Exact) {
        require(split.amounts.values.all { it.currency == amount.currency }) { "Exact amounts in another currency" }
        val sum = split.amounts.values.fold(Money.zero(amount.currency), Money::plus)
        require(sum == amount) { "Exact amounts add up to $sum, not $amount" }
    }
}

/**
 * What the group owes me (positive) or I owe the group (negative), from all [GroupDetails.expenses]:
 * for each expense, + the amount if I paid it, − my share if I take part.
 *
 * This is the number the server will compute (ADR-002); until then the in-memory repository uses it to keep
 * balances consistent when an expense changes.
 */
public fun myBalance(
    members: List<Member>,
    expenses: List<Expense>,
    currency: Currency,
): Money {
    val me = members.single { it.isMe }.id
    return expenses.fold(Money.zero(currency)) { balance, expense ->
        val paid = if (expense.paidBy == me) expense.amount else Money.zero(currency)
        val share = expense.shares(me)[me] ?: Money.zero(currency)
        balance + paid - share
    }
}
