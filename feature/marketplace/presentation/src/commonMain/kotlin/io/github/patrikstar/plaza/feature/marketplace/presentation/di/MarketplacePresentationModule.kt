package io.github.patrikstar.plaza.feature.marketplace.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceMiniApp
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. Needs `Today` from the app graph. */
public val marketplacePresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { MarketplaceMiniApp } bind MiniApp::class
    viewModel<FeedViewModel>()
    viewModel<ListingViewModel>()
    viewModel<CheckoutViewModel>()
    viewModel<ListingFormViewModel>()
    viewModel<MyListingsViewModel>()
    viewModel<OrdersViewModel>()
    viewModel<OrderViewModel>()
}
