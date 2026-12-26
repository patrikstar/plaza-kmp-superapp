import Shared
import SwiftUI

/// Marketplace's `Route → View` mapping, exhaustive like `SplitDestination`.
struct MarketplaceDestination: View {
    let route: any MarketplaceRoute

    var body: some View {
        switch onEnum(of: route) {
        case .feed:
            FeedView()
        case .listing(let listing):
            ListingView(route: listing)
        case .form(let form):
            ListingFormView(route: form)
        case .myListings:
            MyListingsView()
        case .checkout(let checkout):
            CheckoutView(route: checkout)
        case .orders:
            OrdersView()
        case .order(let order):
            OrderView(route: order)
        }
    }
}
