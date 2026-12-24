package io.github.patrikstar.plaza.feature.banking.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.HomeTab
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructor is `internal`. Needs `AccountsSource` from Accounts. The main
 * screen's `List<MiniApp>` resolves to `getAll()` (ADR-041).
 */
public val bankingPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }`.
    single { HomeTab } bind AppTab::class
    viewModel<OverviewViewModel>()
}
