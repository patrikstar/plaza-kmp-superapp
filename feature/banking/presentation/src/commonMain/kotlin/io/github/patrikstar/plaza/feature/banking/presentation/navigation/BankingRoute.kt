package io.github.patrikstar.plaza.feature.banking.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface BankingRoute : Route {
    /** The app's main screen: my accounts and cards, and the mini-apps (ADR-041). */
    public data object Overview : BankingRoute
}
