package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * What to look for; every condition must hold.
 *
 * @property text words from the title or the description; parts of words count.
 * @property currency of the price. Prices in different ones can't be compared, so [minPrice], [maxPrice] and
 *   [isCheapestFirst] need it.
 * @property isCheapestFirst otherwise the newest are first.
 */
public data class ListingQuery(
    val text: String = "",
    val category: ListingCategory? = null,
    val condition: ListingCondition? = null,
    val currency: Currency? = null,
    val minPrice: Money? = null,
    val maxPrice: Money? = null,
    val isCheapestFirst: Boolean = false,
) {
    init {
        require(currency != null || !isCheapestFirst) { "The cheapest in which currency?" }
        require(listOfNotNull(minPrice, maxPrice).all { it.currency == currency }) { "Prices must be in $currency" }
    }

    /** Whether this is the whole feed, as it opens. */
    val isEverything: Boolean get() = this == Everything

    public companion object {
        public val Everything: ListingQuery = ListingQuery()
    }
}

/**
 * @property next where the page after this one starts; `null` on the last.
 * @property isSaved there was no connection: these are the ones this device saw last.
 */
public data class ListingPage(val listings: List<ListingSummary>, val next: String?, val isSaved: Boolean = false)
