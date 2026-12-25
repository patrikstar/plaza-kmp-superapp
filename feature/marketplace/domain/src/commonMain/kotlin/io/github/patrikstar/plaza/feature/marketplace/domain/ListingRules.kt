package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.shared.kernel.Currency

/** What a listing may have. The server checks the same (ADR-050). */
public object ListingRules {
    public const val MAX_TITLE_LENGTH: Int = 80
    public const val MAX_DESCRIPTION_LENGTH: Int = 4_000
    public const val MAX_CITY_LENGTH: Int = 60
    public const val MAX_PHOTOS: Int = 8
    public const val MAX_SEARCH_LENGTH: Int = 100
    public const val MAX_PRICE_MINOR: Long = 1_000_000_000

    /** The first is the one a new listing starts with. */
    public val currencies: List<Currency> = listOf(Currency.UAH, Currency.EUR, Currency.USD)
}
