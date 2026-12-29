package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money

public data class SettlementId(val value: String)

/**
 * A payment between two members, recorded in the group (ADR-020). The money moves outside the app for now (simulated):
 * the record only changes the balances — [from] owes [amount] less, [to] is owed [amount] less.
 *
 * @property isBankPayment the money did move, through Banking (ADR-030): it can't be deleted.
 * @property isUnsent only on this device so far, because the server can't be reached.
 */
public data class Settlement(
    val id: SettlementId,
    val from: MemberId,
    val to: MemberId,
    val amount: Money,
    val isBankPayment: Boolean = false,
    val isUnsent: Boolean = false,
) {
    init {
        require(amount.isPositive) { "A settlement moves a positive amount, was $amount" }
        require(from != to) { "Nobody pays themselves" }
    }
}
