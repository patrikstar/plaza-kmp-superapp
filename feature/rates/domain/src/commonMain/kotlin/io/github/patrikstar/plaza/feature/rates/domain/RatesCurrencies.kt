package io.github.patrikstar.plaza.feature.rates.domain

import io.github.patrikstar.plaza.shared.kernel.Currency

/**
 * The currencies the mini-app offers (ADR-023): a fixed set of widely used ones, not all of the source's 200+, which
 * include crypto assets. Ordered as shown. Fraction digits per ISO 4217.
 */
public object RatesCurrencies {
    public val all: List<Currency> = listOf(
        Currency.EUR,
        Currency.USD,
        Currency.UAH,
        Currency("GBP", 2),
        Currency("PLN", 2),
        Currency("CHF", 2),
        Currency("CZK", 2),
        Currency("JPY", 0),
        Currency("CAD", 2),
        Currency("AUD", 2),
        Currency("SEK", 2),
        Currency("NOK", 2),
        Currency("DKK", 2),
        Currency("CNY", 2),
        Currency("TRY", 2),
    )

    /** Until preferences exist (M2): the first screen shows rates from the euro. */
    public val defaultBase: Currency = Currency.EUR

    public fun byCode(code: String): Currency? = all.firstOrNull { it.code == code }
}
