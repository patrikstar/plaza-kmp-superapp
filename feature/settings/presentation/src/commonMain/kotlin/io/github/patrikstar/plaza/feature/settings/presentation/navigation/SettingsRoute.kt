package io.github.patrikstar.plaza.feature.settings.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface SettingsRoute : Route {
    public data object Settings : SettingsRoute
}
