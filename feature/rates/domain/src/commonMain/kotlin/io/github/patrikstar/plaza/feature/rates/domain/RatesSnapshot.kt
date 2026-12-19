package io.github.patrikstar.plaza.feature.rates.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate

/**
 * The rates from [base] to every other [RatesCurrencies.all] currency the source knows, in that list's order.
 *
 * [isStale]: the latest refresh failed and these are the last rates loaded before it (ADR-023: the cache keeps
 * serving them, the UI says so).
 */
public data class RatesSnapshot(
    val base: Currency,
    val rates: List<ExchangeRate>,
    val isStale: Boolean = false,
)
