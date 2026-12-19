package io.github.patrikstar.plaza.feature.rates.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesRoute
import io.github.patrikstar.plaza.feature.rates.ui.basepicker.BasePickerRoute
import io.github.patrikstar.plaza.feature.rates.ui.rates.RatesRoute as RatesScreenRoute

/** Every `RatesRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.ratesEntries() {
    entry<RatesRoute.Rates> { RatesScreenRoute() }
    entry<RatesRoute.PickBase> { BasePickerRoute() }
}
