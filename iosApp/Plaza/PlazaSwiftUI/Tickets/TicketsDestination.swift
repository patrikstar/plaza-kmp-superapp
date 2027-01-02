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
