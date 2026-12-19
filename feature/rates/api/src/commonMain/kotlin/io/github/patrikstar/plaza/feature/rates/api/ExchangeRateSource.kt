package io.github.patrikstar.plaza.feature.rates.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate

/** Today's rates for other mini-apps (ADR-026), from the same source and cache as the Exchange rates screen. */
public fun interface ExchangeRateSource {
    /**
     * How many [to] one [from] buys. Fails with a network code (ADR-009) when offline with nothing cached, or with
     * `CommonErrorCodes.NOT_FOUND` when the source doesn't quote the pair.
     */
    public suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate>
}
