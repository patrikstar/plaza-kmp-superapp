package io.github.patrikstar.plaza.feature.subscriptions.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.feature.subscriptions.domain.CalculateTotals
import io.github.patrikstar.plaza.feature.subscriptions.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsBadge
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsMiniApp
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. Needs `Today` from the app graph, `AccountsSource` from Accounts,
 * `ExchangeRateSource` from Rates and `AppSettingsSource` from Settings.
 */
public val subscriptionsPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { SubscriptionsMiniApp } bind MiniApp::class
    single<SubscriptionsBadge>() bind MiniAppBadge::class
    factory<CalculateTotals>()
    factory<ObservePayingCards>()
    viewModel<SubscriptionListViewModel>()
    viewModel<ServicesViewModel>()
    viewModel<SubscriptionFormViewModel>()
}
