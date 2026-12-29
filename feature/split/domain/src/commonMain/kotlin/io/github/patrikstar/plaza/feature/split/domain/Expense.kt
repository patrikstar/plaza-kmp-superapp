package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money

public data class ExpenseId(val value: String)

/**
 * Something one member paid for the group, shared as [split] says (ADR-019).
 *
 * @property amount the full amount paid, always positive, in the group's currency.
 * @property paidBy may or may not be one of the participants.
 * @property bankPaymentId the payment of my bank it was made from (ADR-054), `null` for none.
 * @property changedBy who changed it last; `null` when nobody has since it was added.
 * @property isUnsent the expense, or my change to it, is only on this device so far, because the server can't be reached.
 */
public data class Expense(
    val id: ExpenseId,
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val split: Split,
    val bankPaymentId: String? = null,
    val changedBy: MemberId? = null,
    val isUnsent: Boolean = false,
) {
    init {
        requireValidExpense(amount, split)
    }

    /** Who shares the cost, in the split's order. */
    val participants: List<MemberId> get() = split.participants

    /** What each participant owes for this expense, in participant order. Sums to [amount] exactly. */
    public fun shares(): Map<MemberId, Money> = split.shares(amount, paidBy)

    /** [member]'s share goes to the other participants ([MemberRemoval.RedistributeShares]). */
    public fun withoutParticipant(member: MemberId): Expense = copy(split = split.without(member, paidBy))
}

/**
 * An expense as the user entered it, to add or to replace an existing one: no id (the repository keeps or assigns
 * it, later the server). Same rules as [Expense].
 *
 * @property bankPaymentId only for a new expense: replacing one keeps the payment it was made from.
 */
public data class ExpenseDraft(
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val split: Split,
    val bankPaymentId: String? = null,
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
