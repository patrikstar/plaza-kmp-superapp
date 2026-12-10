package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/** Typed id: a `GroupId` can't be passed where an `ExpenseId` is expected. Data class for a clean Swift export. */
public data class GroupId(val value: String)

/**
 * A group of people sharing expenses (a trip, a flat, a dinner).
 *
 * @property myBalance what the group owes me (positive) or I owe the group (negative), in [currency].
 */
public data class Group(
    val id: GroupId,
    val name: String,
    val currency: Currency,
    val myBalance: Money,
    val memberCount: Int,
) {
    init {
        require(myBalance.currency == currency) { "Balance currency ${myBalance.currency} != group currency $currency" }
        require(memberCount >= 1) { "A group has at least one member (me)" }
    }
}
