package io.github.patrikstar.plaza.feature.marketplace.contract

import io.ktor.resources.Resource
import kotlinx.serialization.SerialName

/** What people sell to each other (ADR-050); every route needs an access token. */
@Resource("/v1/marketplace")
public class MarketplaceApi {

    /**
     * `GET` → [ListingsResponse]: what is for sale and meets every condition. Without any, everything, the newest first.
     *
     * @property text words that must all be in the title or the description, in any case; parts of words count.
     * @property category one of [ListingCategories].
     * @property condition one of [ListingConditions].
     * @property currency of the price. Needed with a price limit and with [ListingSorts.CHEAPEST].
     * @property sort one of [ListingSorts]; the newest first when missing.
     * @property after the previous page's [ListingsResponse.next].
     * @property limit up to [MarketplaceRules.MAX_PAGE_SIZE].
     */
    @Resource("listings")
    public class Listings(
        public val parent: MarketplaceApi = MarketplaceApi(),
        @SerialName("q") public val text: String? = null,
        public val category: String? = null,
        public val condition: String? = null,
        public val currency: String? = null,
        public val minPrice: Long? = null,
        public val maxPrice: Long? = null,
        public val sort: String? = null,
        public val after: String? = null,
        public val limit: Int? = null,
    )

    /** `GET` → [MyListingsResponse]: all of mine, the newest first. */
    @Resource("listings/mine")
    public class MyListings(public val parent: MarketplaceApi = MarketplaceApi())

    /**
     * - `GET` → [ListingResponse], also one that is reserved or sold.
     * - `PUT` [ListingRequest] → 204: puts it up for sale, or changes mine. The app makes the [id], so it can be repeated.
     * - `DELETE` → 204: takes mine down. It can be repeated.
     *
     * One that somebody has paid for can't be changed: [MarketplaceApiErrorCodes.LISTING_RESERVED].
     */
    @Resource("listings/{id}")
    public class Listing(public val id: String, public val parent: MarketplaceApi = MarketplaceApi())

    /**
     * A photo in one [size] of [PhotoSizes]. The app makes the [id] and sends both sizes before the listing that names it; a
     * photo no listing names is deleted after a day.
     * - `PUT` a JPEG (`image/jpeg`) → 204. Sent again, it stays as it was: what is under an id never changes.
     * - `GET` → the JPEG, which may be kept forever.
     */
    @Resource("photos/{id}/{size}")
    public class Photo(
        public val id: String,
        public val size: String,
        public val parent: MarketplaceApi = MarketplaceApi(),
    )

    /**
     * `GET` → [LockersResponse]: where a purchase can be sent (ADR-051).
     *
     * @property text words that must all be in the city or the address; without any, all lockers.
     */
    @Resource("lockers")
    public class Lockers(
        public val parent: MarketplaceApi = MarketplaceApi(),
        @SerialName("q") public val text: String? = null,
    )

    /** `GET` → [MyOrdersResponse]: everything I have bought or sold. */
    @Resource("orders")
    public class MyOrders(public val parent: MarketplaceApi = MarketplaceApi())

    /**
     * A purchase. It begins with a payment that is held for the listing (`PaymentRequest.heldFor` of transfers), and has
     * its [id]. The payment's `heldTerms` is the id of the locker it goes to, or nothing when the two people meet.
     *
     * Each step is a `PUT` without a body → 204 and can be repeated; one that isn't possible now is
     * [MarketplaceApiErrorCodes.ORDER_MOVED_ON].
     */
    @Resource("orders/{id}")
    public class Order(public val id: String, public val parent: MarketplaceApi = MarketplaceApi()) {

        /** The seller has given it to the buyer, or put the parcel into a locker. */
        @Resource("handed-over")
        public class HandedOver(public val parent: Order)

        /** The buyer opens the locker and takes the parcel out. */
        @Resource("collected")
        public class Collected(public val parent: Order)

        /** The buyer has it: the money goes to the seller. */
        @Resource("received")
        public class Received(public val parent: Order)

        /**
         * The money goes back to the buyer. After [HandedOver] only the seller can, and nobody while a parcel is on its way.
         */
        @Resource("cancelled")
        public class Cancelled(public val parent: Order)
    }
}

/** Text frames the server sends through the live connection (ADR-035) that belong to the marketplace. */
public object MarketplaceSignal {
    /** One of my orders is new or has changed: ask for [MarketplaceApi.MyOrders] and [MarketplaceApi.MyListings]. */
    public const val CHANGED: String = """{"type":"marketplace_changed"}"""
}

/** Error codes of [MarketplaceApi] (the ADR-009 catalog). */
public object MarketplaceApiErrorCodes {
    /** 409: no open account in the currency of the price, so the money would have nowhere to go. */
    public const val ACCOUNT_NEEDED: String = "marketplace.listing.account_needed"

    /** 409: somebody has paid for it. */
    public const val LISTING_RESERVED: String = "marketplace.listing.reserved"

    /** 409: the order was cancelled, or is a step further, maybe by the other person: ask for it again. */
    public const val ORDER_MOVED_ON: String = "marketplace.order.moved_on"

    /** For the field `photoIds`: a photo isn't here in both sizes, or belongs to something else. */
    public const val PHOTO_MISSING: String = "marketplace.photo.missing"

    /** 413: larger than [PhotoSizes.maxBytes]. */
    public const val PHOTO_TOO_LARGE: String = "marketplace.photo.too_large"

    /** 422: not a JPEG. */
    public const val PHOTO_UNREADABLE: String = "marketplace.photo.unreadable"
}

/** What the server accepts. */
public object MarketplaceRules {
    public const val MAX_TITLE_LENGTH: Int = 80
    public const val MAX_DESCRIPTION_LENGTH: Int = 4_000
    public const val MAX_CITY_LENGTH: Int = 60
    public const val MAX_PHOTOS: Int = 8
    public const val MAX_SEARCH_LENGTH: Int = 100
    public const val DEFAULT_PAGE_SIZE: Int = 20
    public const val MAX_PAGE_SIZE: Int = 50

    /** Ten million in the major unit: enough for a house, and far from the limits of a `Long`. */
    public const val MAX_PRICE_MINOR: Long = 1_000_000_000

    /** ISO 4217 codes; the bank must have accounts in them. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")
}

/** Values of [MarketplaceApi.Photo.size]. */
public object PhotoSizes {
    /** For the listing itself. */
    public const val FULL: String = "full"

    /** For lists. */
    public const val PREVIEW: String = "preview"
    public val ALL: List<String> = listOf(FULL, PREVIEW)

    /** `null` for a size there isn't. */
    public fun maxBytes(size: String): Int? = when (size) {
        FULL -> 1024 * 1024
        PREVIEW -> 100 * 1024
        else -> null
    }
}
