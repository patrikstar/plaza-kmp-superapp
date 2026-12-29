package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

public data class GroupId(val value: String)

/**
 * @property myBalance positive: the group owes me; negative: I owe the group.
 * @property hasUnsentChanges something in it is only on this device so far, because the server can't be reached.
 */
public data class Group(
    val id: GroupId,
    val name: String,
    val currency: Currency,
    val myBalance: Money,
    val memberCount: Int,
    val hasUnsentChanges: Boolean = false,
) {
    init {
        require(myBalance.currency == currency) { "Balance currency ${myBalance.currency} != group currency $currency" }
        require(memberCount >= 1) { "A group has at least one member (me)" }
    }
}
