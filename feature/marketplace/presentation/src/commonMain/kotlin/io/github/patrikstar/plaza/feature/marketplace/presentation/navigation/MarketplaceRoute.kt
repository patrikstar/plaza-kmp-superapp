package io.github.patrikstar.plaza.feature.marketplace.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/** Public and sealed for the SwiftUI app, like the other features' routes (ADR-008). */
public sealed interface MarketplaceRoute : Route {
    /** The start screen: everything for sale, and the search. */
    public data object Feed : MarketplaceRoute

    public data class Listing(val listingId: String) : MarketplaceRoute

    /** How a purchase gets to me, before I pay for it (ADR-051). */
    public data class Checkout(val listingId: String) : MarketplaceRoute

    /** @property listingId the one to change; `null` for a new one. */
    public data class Form(val listingId: String? = null) : MarketplaceRoute

    public data object MyListings : MarketplaceRoute

    /** What I have bought and sold. */
    public data object Orders : MarketplaceRoute

    public data class Order(val orderId: String) : MarketplaceRoute
}
