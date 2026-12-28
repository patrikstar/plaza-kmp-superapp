package io.github.patrikstar.plaza.feature.split.api

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * Split's groups as other mini-apps see them (ADR-026): read-only, ids as plain strings, only my side of each
 * expense. The Budget imports from it.
 */
public interface SplitExpensesSource {
    /** Every group, in Split's order. */
    public fun observeGroups(): Flow<List<SplitGroupSummary>>

    /** My shares in the group, newest expense first; `null` when there is no such group. */
    public fun observeMyShares(groupId: String): Flow<SplitGroupShares?>
}

public data class SplitGroupSummary(
    val id: String,
    val name: String,
    val currency: Currency,
)

/** [shares]: only the expenses I take part in, so every share is positive. */
public data class SplitGroupShares(
    val group: SplitGroupSummary,
    val shares: List<SplitExpenseShare>,
)

/**
 * What one expense cost me: my part of it, whoever paid. In the group's currency.
 *
 * @property bankPaymentId the payment of my bank it was made from (ADR-054), `null` for none.
 */
public data class SplitExpenseShare(
    val expenseId: String,
    val title: String,
    val myShare: Money,
    val bankPaymentId: String? = null,
) {
    init {
        require(myShare.isPositive) { "A share I take part in is positive, was $myShare" }
    }
}
