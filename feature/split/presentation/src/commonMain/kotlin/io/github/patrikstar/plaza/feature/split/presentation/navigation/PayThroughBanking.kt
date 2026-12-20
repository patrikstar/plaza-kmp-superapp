package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Pays my debt to a member through Banking (ADR-030): opens Banking's send screen for [SplitDebtPayment.amount] to
 * them. When the payment completes, the app graph records the settlement in the group. Split knows no other feature
 * (ADR-004): the app graph implements this, like [MoveExpensesToBudget].
 */
public fun interface PayThroughBanking {
    public fun open(payment: SplitDebtPayment)
}

/** I ([fromMemberId]) pay [toName] ([toMemberId]) [amount], in the group's currency. */
public data class SplitDebtPayment(
    val groupId: String,
    val groupName: String,
    val fromMemberId: String,
    val toMemberId: String,
    val toName: String,
    val amount: Money,
)
