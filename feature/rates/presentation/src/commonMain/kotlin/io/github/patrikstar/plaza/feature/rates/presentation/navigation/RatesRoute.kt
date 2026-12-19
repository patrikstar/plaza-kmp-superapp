package io.github.patrikstar.plaza.feature.rates.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface RatesRoute : Route {
    public data object Rates : RatesRoute

    /** Picks the currency the rates are from; the choice goes through `SelectedBaseCurrency`. */
    public data object PickBase : RatesRoute, ModalRoute
}
