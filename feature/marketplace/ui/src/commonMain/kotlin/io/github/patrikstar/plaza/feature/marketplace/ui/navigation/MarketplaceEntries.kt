package io.github.patrikstar.plaza.feature.marketplace.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.checkout.CheckoutRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.feed.FeedRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.form.ListingFormRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.listing.ListingRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.mine.MyListingsRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.order.OrderRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.orders.OrdersRoute

/** Every `MarketplaceRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.marketplaceEntries() {
    entry<MarketplaceRoute.Feed> { FeedRoute() }
    entry<MarketplaceRoute.Listing> { route -> ListingRoute(route) }
    entry<MarketplaceRoute.Checkout> { route -> CheckoutRoute(route) }
    entry<MarketplaceRoute.Form> { route -> ListingFormRoute(route) }
    entry<MarketplaceRoute.MyListings> { MyListingsRoute() }
    entry<MarketplaceRoute.Orders> { OrdersRoute() }
    entry<MarketplaceRoute.Order> { route -> OrderRoute(route) }
}
