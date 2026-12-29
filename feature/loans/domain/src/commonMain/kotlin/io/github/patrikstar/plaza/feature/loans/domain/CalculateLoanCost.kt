package io.github.patrikstar.plaza.feature.loans.domain

import io.github.patrikstar.plaza.shared.kernel.Money

/** What a loan would cost, before anything is sent: by the same rule as the server's (ADR-055). */
public fun interface CalculateLoanCost {
    /** @param amount more than zero. */
    public operator fun invoke(amount: Money, rateBasisPoints: Int, months: Int): LoanCost
}

/**
 * @property monthly the last payment may be a little smaller.
 * @property total all payments together.
 */
public data class LoanCost(val monthly: Money, val total: Money)
