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
 * @property status one of [ListingStatuses]; only mine can be anything but active here.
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
    val status: String = ListingStatuses.ACTIVE,
)

/**
 * @property photoIds in the seller's order, the cover first.
 * @property status one of [ListingStatuses].
 */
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
    val status: String = ListingStatuses.ACTIVE,
)

@Serializable
public data class SellerResponse(val id: String, val name: String)

/** @property orders the newest first; always complete. */
@Serializable
public data class MyOrdersResponse(val orders: List<OrderResponse>)

/**
 * A purchase, as both people see it.
 *
 * @property title of the listing when it was bought.
 * @property coverPhotoId `null` once the listing and its photos are gone.
 * @property personId the user id of the other one: the seller of what I bought, or the buyer of what I sold.
 * @property status one of [OrderStatuses].
 * @property deadline when the order ends by itself: money for what nobody handed over goes back, for what nobody
 *   confirmed to the seller. `null` once it is over.
 * @property endedBy one of [OrderEnders]; `null` until it is over.
 * @property parcel how it gets to the buyer; `null` when the two people meet.
 */
@Serializable
public data class OrderResponse(
    val id: String,
    val listingId: String,
    val title: String,
    val coverPhotoId: String?,
    val priceMinor: Long,
    val currency: String,
    val isMineToSell: Boolean,
    val personId: String,
    val personName: String,
    val status: String,
    val createdAt: Long,
    val deadline: Long? = null,
    val endedBy: String? = null,
    val parcel: ParcelResponse? = null,
)

/**
 * A parcel with a purchase (ADR-051), as the delivery service sees it.
 *
 * @property status one of [ParcelStatuses].
 * @property acceptedAt epoch milliseconds, like the other times; `null` until then.
 * @property collectBy when it goes back to the seller; only while it waits in the [locker].
 */
@Serializable
public data class ParcelResponse(
    val number: String,
    val status: String,
    val locker: LockerResponse,
    val acceptedAt: Long? = null,
    val sentAt: Long? = null,
    val readyAt: Long? = null,
    val collectedAt: Long? = null,
    val collectBy: Long? = null,
)

/** @property id short, and printed on the locker. */
@Serializable
public data class LockerResponse(val id: String, val city: String, val address: String)

/** @property lockers in the order of their cities; not more than a list can show, so a search has to be narrower. */
@Serializable
public data class LockersResponse(val lockers: List<LockerResponse>)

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

/** Values of [ListingResponse.status]. */
public object ListingStatuses {
    public const val ACTIVE: String = "active"

    /** Somebody has paid for it, and the order isn't over. */
    public const val RESERVED: String = "reserved"
    public const val SOLD: String = "sold"
}

/** Values of [OrderResponse.status], in their order. */
public object OrderStatuses {
    /** The money is held, and the seller has to hand it over. */
    public const val PAID: String = "paid"

    /** The delivery service has the parcel, until the buyer collects it. */
    public const val SHIPPED: String = "shipped"

    /** The buyer has to confirm that they have it, and that it is what they bought. */
    public const val HANDED_OVER: String = "handed_over"

    /** The seller has the money. */
    public const val COMPLETED: String = "completed"

    /** The buyer has the money back. */
    public const val CANCELLED: String = "cancelled"
}

/** Values of [OrderResponse.endedBy]. */
public object OrderEnders {
    public const val BUYER: String = "buyer"
    public const val SELLER: String = "seller"

    /** Nobody did anything until [OrderResponse.deadline]. */
    public const val DEADLINE: String = "deadline"

    /** Nobody collected the parcel, and it went back. */
    public const val DELIVERY: String = "delivery"
}

/** Values of [ParcelResponse.status], in their order. */
public object ParcelStatuses {
    /** The seller has to put it into a locker. */
    public const val ANNOUNCED: String = "announced"
    public const val ACCEPTED: String = "accepted"
    public const val IN_TRANSIT: String = "in_transit"

    /** In the buyer's locker. */
    public const val READY: String = "ready"
    public const val COLLECTED: String = "collected"
    public const val RETURNED: String = "returned"

    /** The order was over before anybody handed it in. */
    public const val CANCELLED: String = "cancelled"
}

/** Values of [MarketplaceApi.Listings.sort]. */
public object ListingSorts {
    public const val NEWEST: String = "newest"

    /** Needs a currency: prices in different ones can't be compared. */
    public const val CHEAPEST: String = "cheapest"
    public val ALL: List<String> = listOf(NEWEST, CHEAPEST)
}
