package io.github.patrikstar.plaza.feature.marketplace.domain

/** The marketplace's codes in the ADR-009 catalog; the server sends the same. */
public object MarketplaceErrorCodes {
    /** The seller has no open account in the currency of the price, so the money would have nowhere to go. */
    public const val ACCOUNT_NEEDED: String = "marketplace.listing.account_needed"
}
