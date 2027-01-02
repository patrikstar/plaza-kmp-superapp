package io.github.patrikstar.plaza.feature.tickets.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.ui.checkout.CheckoutRoute
import io.github.patrikstar.plaza.feature.tickets.ui.film.FilmRoute
import io.github.patrikstar.plaza.feature.tickets.ui.order.OrderRoute
import io.github.patrikstar.plaza.feature.tickets.ui.orders.MyTicketsRoute
import io.github.patrikstar.plaza.feature.tickets.ui.search.SearchRoute
import io.github.patrikstar.plaza.feature.tickets.ui.seats.SeatsRoute
import io.github.patrikstar.plaza.feature.tickets.ui.trains.TrainsRoute

/** Every `TicketsRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.ticketsEntries() {
    entry<TicketsRoute.Search> { SearchRoute() }
    entry<TicketsRoute.Trains> { route -> TrainsRoute(route) }
    entry<TicketsRoute.Film> { route -> FilmRoute(route) }
    entry<TicketsRoute.Seats> { route -> SeatsRoute(route) }
    entry<TicketsRoute.Checkout> { route -> CheckoutRoute(route) }
    entry<TicketsRoute.MyTickets> { MyTicketsRoute() }
    entry<TicketsRoute.Order> { route -> OrderRoute(route) }
}
