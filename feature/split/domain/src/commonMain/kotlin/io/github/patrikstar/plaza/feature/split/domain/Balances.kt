package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/** One payment that moves the group towards settled: [from] pays [to] [amount] (always positive). */
public data class Transfer(
    val from: MemberId,
    val to: MemberId,
    val amount: Money,
) {
    init {
        require(amount.isPositive) { "A transfer moves a positive amount, was $amount" }
        require(from != to) { "Nobody pays themselves" }
    }
}

/**
 * Every member's net balance, in [members] order: positive — the group owes them, negative — they owe the group.
 * For each expense the payer gets + the amount and every participant − their share (ADR-019); for each settlement the
 * payer gets + the amount and the receiver − the amount. So the balances always add up to zero. Removed members are
 * included: their balance stays until it is settled (ADR-020).
 */
public fun balances(
    members: List<Member>,
    expenses: List<Expense>,
    currency: Currency,
    settlements: List<Settlement> = emptyList(),
): Map<MemberId, Money> {
    val me = members.single { it.isMe }.id
    val balances = members.associateTo(LinkedHashMap()) { it.id to Money.zero(currency) }
    fun add(member: MemberId, amount: Money) {
        balances[member] = balances.getValue(member) + amount
    }
    expenses.forEach { expense ->
        add(expense.paidBy, expense.amount)
        expense.shares(me).forEach { (member, share) -> add(member, -share) }
    }
    settlements.forEach { settlement ->
        add(settlement.from, settlement.amount)
        add(settlement.to, -settlement.amount)
    }
    return balances
}

/**
 * What the group owes me (positive) or I owe the group (negative). This is the number the server will compute
 * (ADR-002); until then the in-memory repository uses it to keep `Group.myBalance` consistent.
 */
public fun myBalance(
    members: List<Member>,
    expenses: List<Expense>,
    currency: Currency,
    settlements: List<Settlement> = emptyList(),
): Money = balances(members, expenses, currency, settlements).getValue(members.single { it.isMe }.id)

/**
 * "Who pays whom" (ADR-020): a greedy settlement plan. While someone owes, the member who owes the most pays the member
 * who is owed the most as much as settles one of them; ties go to the earlier member in [balances] order, so every
 * client shows the same plan. At most `n − 1` transfers for `n` members with a non-zero balance — not always the
 * minimum (that is NP-hard), but simple, stable and easy to follow.
 *
 * @param balances net balances that add up to zero, e.g. from [balances].
 */
public fun simplifyDebts(balances: Map<MemberId, Money>): List<Transfer> {
    val currency = balances.values.firstOrNull()?.currency ?: return emptyList()
    val total = balances.values.fold(Money.zero(currency), Money::plus)
    require(total.isZero) { "Balances must add up to zero, was $total" }

    val order = balances.keys.withIndex().associate { (index, id) -> id to index }
    val remaining = balances.mapValuesTo(LinkedHashMap()) { it.value.amountMinor }
    val transfers = mutableListOf<Transfer>()
    while (true) {
        val debtor = remaining.extremeBy(order) { -it } ?: break
        val creditor = remaining.extremeBy(order) { it } ?: break
        val amount = minOf(-remaining.getValue(debtor), remaining.getValue(creditor))
        transfers += Transfer(debtor, creditor, Money(amount, currency))
        remaining[debtor] = remaining.getValue(debtor) + amount
        remaining[creditor] = remaining.getValue(creditor) - amount
    }
    return transfers
}

/** The member with the largest positive `score(balance)`, the earliest in [order] on a tie; `null` if none. */
private fun Map<MemberId, Long>.extremeBy(order: Map<MemberId, Int>, score: (Long) -> Long): MemberId? = entries
    .filter { score(it.value) > 0 }
    .minWithOrNull(compareByDescending<Map.Entry<MemberId, Long>> { score(it.value) }.thenBy { order.getValue(it.key) })
    ?.key
