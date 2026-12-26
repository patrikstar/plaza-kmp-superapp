package io.github.patrikstar.plaza.feature.marketplace.domain

/** The marketplace's codes in the ADR-009 catalog; the server sends the same. */
public object MarketplaceErrorCodes {
    /** The seller has no open account in the currency of the price, so the money would have nowhere to go. */
    public const val ACCOUNT_NEEDED: String = "marketplace.listing.account_needed"

    /** Somebody has paid for the listing, so it can't be changed or taken down. */
    public const val LISTING_RESERVED: String = "marketplace.listing.reserved"

    /** The order is a step further, maybe by the other person. */
    public const val ORDER_MOVED_ON: String = "marketplace.order.moved_on"
}
