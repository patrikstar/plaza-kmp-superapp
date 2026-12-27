import Shared
import SwiftUI

/// Subscriptions' `Route → View` mapping, exhaustive like `SplitDestination`.
struct SubscriptionsDestination: View {
    let route: any SubscriptionsRoute

    var body: some View {
        switch onEnum(of: route) {
        case .list:
            SubscriptionListView()
        case .services:
            ServicesView()
        case .form(let form):
            SubscriptionFormView(route: form)
        }
    }
}
