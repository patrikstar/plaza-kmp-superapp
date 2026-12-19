package io.github.patrikstar.plaza.feature.rates.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Currency

public interface ExchangeRatesRepository {
    /**
     * The rates for [base]. Served from the cache while it is fresh, unless [forceRefresh] (pull to refresh).
     *
     * When loading fails but rates for [base] were loaded before, succeeds with those, marked
     * [RatesSnapshot.isStale]. Fails (ADR-009 code) only when there is nothing to show.
     */
    public suspend fun rates(base: Currency, forceRefresh: Boolean = false): Outcome<RatesSnapshot>
}
