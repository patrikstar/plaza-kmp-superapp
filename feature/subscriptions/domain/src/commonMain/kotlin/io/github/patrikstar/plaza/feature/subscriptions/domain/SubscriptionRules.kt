package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.shared.kernel.Currency

/** What a subscription may have. The server checks the same (ADR-052). */
public object SubscriptionRules {
    public const val MAX_NAME_LENGTH: Int = 60
    public const val MAX_AMOUNT_MINOR: Long = 100_000_000

    /** Years a first payment can be in. */
    public val firstYears: IntRange = 2000..2100
    public val currencies: List<Currency> = listOf(Currency.UAH, Currency.EUR, Currency.USD)
}
