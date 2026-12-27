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
        case .checkout, .orders, .order:
            // Not reachable yet: the mini-app's icon comes with these screens.
            EmptyView()
        }
    }
}
