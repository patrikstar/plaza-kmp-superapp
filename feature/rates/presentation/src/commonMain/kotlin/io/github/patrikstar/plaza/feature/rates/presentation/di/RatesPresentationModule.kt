package io.github.patrikstar.plaza.feature.rates.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import io.github.patrikstar.plaza.feature.rates.presentation.basepicker.BasePickerViewModel
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesMiniApp
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RatesViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. */
public val ratesPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { RatesMiniApp } bind MiniApp::class
    single<SelectedBaseCurrency>()
    viewModel<RatesViewModel>()
    viewModel<BasePickerViewModel>()
}
