package io.github.patrikstar.plaza.feature.marketplace.contract

import kotlinx.serialization.Serializable

/** @property next for the page after this one; `null` on the last. */
@Serializable
public data class ListingsResponse(val listings: List<ListingSummaryResponse>, val next: String? = null)

@Serializable
public data class MyListingsResponse(val listings: List<ListingSummaryResponse>)

/**
 * A listing in a list.
 *
 * @property coverPhotoId its first photo.
 * @property publishedAt epoch milliseconds; an edit doesn't change it.
 */
@Serializable
public data class ListingSummaryResponse(
    val id: String,
    val title: String,
    val priceMinor: Long,
    val currency: String,
    val category: String,
    val condition: String,
    val city: String,
    val coverPhotoId: String,
    val publishedAt: Long,
)

/** @property photoIds in the seller's order, the cover first. */
@Serializable
public data class ListingResponse(
    val id: String,
    val seller: SellerResponse,
    val title: String,
    val description: String,
    val priceMinor: Long,
    val currency: String,
    val category: String,
    val condition: String,
    val city: String,
    val photoIds: List<String>,
    val publishedAt: Long,
)

@Serializable
public data class SellerResponse(val id: String, val name: String)

/**
 * @property currency one of [MarketplaceRules.CURRENCIES].
 * @property category one of [ListingCategories].
 * @property condition one of [ListingConditions].
 * @property photoIds 1 to [MarketplaceRules.MAX_PHOTOS], the cover first.
 */
@Serializable
public data class ListingRequest(
    val title: String,
    val description: String,
    val priceMinor: Long,
    val currency: String,
    val category: String,
    val condition: String,
    val city: String,
    val photoIds: List<String>,
)

/** Values of `category`. */
public object ListingCategories {
    public const val ELECTRONICS: String = "electronics"
    public const val HOME: String = "home"
    public const val CLOTHES: String = "clothes"
    public const val KIDS: String = "kids"
    public const val SPORT: String = "sport"
    public const val TRANSPORT: String = "transport"
    public const val BOOKS: String = "books"
    public const val OTHER: String = "other"
    public val ALL: List<String> = listOf(ELECTRONICS, HOME, CLOTHES, KIDS, SPORT, TRANSPORT, BOOKS, OTHER)
}

/** Values of `condition`. */
public object ListingConditions {
    public const val NEW: String = "new"
    public const val USED: String = "used"
    public val ALL: List<String> = listOf(NEW, USED)
}

/** Values of [MarketplaceApi.Listings.sort]. */
public object ListingSorts {
    public const val NEWEST: String = "newest"

    /** Needs a currency: prices in different ones can't be compared. */
    public const val CHEAPEST: String = "cheapest"
    public val ALL: List<String> = listOf(NEWEST, CHEAPEST)
}
