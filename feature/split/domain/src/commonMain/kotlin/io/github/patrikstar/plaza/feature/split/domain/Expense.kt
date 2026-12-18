package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money

public data class ExpenseId(val value: String)

/**
 * Something one member paid for the group, split equally among [participants] (ADR-018; shares come later).
 *
 * @property amount the full amount paid, always positive, in the group's currency.
 * @property participants who shares the cost, in a stable order (the order decides who gets the remainder when
 * there is no payer among them, see [EqualSplit]). Not empty, no duplicates. The payer may or may not be one of them.
 */
public data class Expense(
    val id: ExpenseId,
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val participants: List<MemberId>,
) {
    init {
        require(amount.isPositive) { "Expense amount must be positive, was $amount" }
        require(participants.isNotEmpty()) { "An expense needs at least one participant" }
        require(participants.toSet().size == participants.size) { "Duplicate participants: $participants" }
    }

    /** What each participant owes for this expense. Sums to [amount] exactly. */
    public fun shares(): Map<MemberId, Money> = EqualSplit.shares(amount, participants, paidBy)

    /** [member]'s share goes to the other participants ([MemberRemoval.RedistributeShares]). */
    public fun withoutParticipant(member: MemberId): Expense =
        if (member !in participants || participants.size == 1) this else copy(participants = participants - member)
}

/**
 * An expense as the user entered it, to add or to replace an existing one: no id (the repository keeps or assigns
 * it, later the server). Same rules as [Expense].
 */
public data class ExpenseDraft(
    val title: String,
    val amount: Money,
    val paidBy: MemberId,
    val participants: List<MemberId>,
) {
    init {
        require(title.isNotBlank()) { "An expense needs a title" }
        require(amount.isPositive) { "Expense amount must be positive, was $amount" }
        require(participants.isNotEmpty()) { "An expense needs at least one participant" }
        require(participants.toSet().size == participants.size) { "Duplicate participants: $participants" }
    }
}
