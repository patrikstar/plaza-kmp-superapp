import Shared
import SwiftUI

/// Tickets' `Route → View` mapping, exhaustive like `SplitDestination`.
struct TicketsDestination: View {
    let route: any TicketsRoute

    var body: some View {
        switch onEnum(of: route) {
        case .search:
            TicketSearchView()
        case .trains(let trains):
            TrainsView(route: trains)
        case .film:
            // The films aren't in this app yet, so nothing leads here (ADR-056, Amendment 1).
            EmptyView()
        case .seats(let seats):
            SeatsView(route: seats)
        case .checkout(let checkout):
            TicketCheckoutView(route: checkout)
        case .myTickets:
            MyTicketsView()
        case .order(let order):
            TicketOrderView(route: order)
        }
    }
}
