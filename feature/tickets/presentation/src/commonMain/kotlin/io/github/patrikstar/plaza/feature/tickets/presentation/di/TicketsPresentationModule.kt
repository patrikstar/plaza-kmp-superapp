package io.github.patrikstar.plaza.feature.tickets.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.feature.tickets.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.film.FilmViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsMiniApp
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.MyTicketsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.search.SearchViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainsViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. Needs `Now` from the app graph and
 * `AccountsSource` from Accounts.
 */
public val ticketsPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { TicketsMiniApp } bind MiniApp::class
    factory<ObservePayingCards>()
    viewModel<SearchViewModel>()
    viewModel<TrainsViewModel>()
    viewModel<FilmViewModel>()
    viewModel<SeatsViewModel>()
    viewModel<TicketCheckoutViewModel>()
    viewModel<MyTicketsViewModel>()
    viewModel<TicketOrderViewModel>()
}
