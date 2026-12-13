package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Equal split of an amount in minor units (ADR-018). Integer math only — no rounding, no lost kopiyky:
 * every participant gets `amount / n`, and the remainder (`amount % n`, fewer than n minor units) goes to ONE
 * member, so the shares always add up to the amount exactly.
 *
 * Who gets the remainder is deterministic, so every client (and later the server) computes the same balances:
 * the payer if they take part, otherwise the first participant in the expense's order.
 * Example: ₴ 100,00 among 3 with the payer taking part → payer 33,34, others 33,33.
 */
public object EqualSplit {

    public fun shares(amount: Money, participants: List<MemberId>, payer: MemberId): Map<MemberId, Money> {
        require(participants.isNotEmpty()) { "Nobody to split between" }
        val count = participants.size.toLong()
        val base = amount.amountMinor / count
        val remainder = amount.amountMinor % count
        val remainderTo = if (payer in participants) payer else participants.first()
        return participants.associateWith { participant ->
            Money(if (participant == remainderTo) base + remainder else base, amount.currency)
        }
    }
}

/**
 * What the group owes me (positive) or I owe the group (negative), from all [GroupDetails.expenses]:
 * for each expense, + the amount if I paid it, − my share if I take part.
 *
 * This is the number the server will compute (ADR-002); until then the in-memory repository uses it to keep
 * balances consistent when an expense is added.
 */
public fun myBalance(
    members: List<Member>,
    expenses: List<Expense>,
    currency: Currency,
): Money {
    val me = members.single { it.isMe }.id
    return expenses.fold(Money.zero(currency)) { balance, expense ->
        val paid = if (expense.paidBy == me) expense.amount else Money.zero(currency)
        val share = expense.shares()[me] ?: Money.zero(currency)
        balance + paid - share
    }
}
