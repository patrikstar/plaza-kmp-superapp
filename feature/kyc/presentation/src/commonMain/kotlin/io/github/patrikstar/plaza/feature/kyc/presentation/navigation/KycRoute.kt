package io.github.patrikstar.plaza.feature.kyc.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/** Public and sealed for the SwiftUI app, like the other features' routes (ADR-008). */
public sealed interface KycRoute : Route {
    /** The start screen: how far my application is, and what to do next. */
    public data object Status : KycRoute

    /** The application, step by step. */
    public data object Form : KycRoute
}
