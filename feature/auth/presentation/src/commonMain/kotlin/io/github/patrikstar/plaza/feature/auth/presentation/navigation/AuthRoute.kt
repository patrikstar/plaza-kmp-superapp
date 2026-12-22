package io.github.patrikstar.plaza.feature.auth.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface AuthRoute : Route {
    public data object SignIn : AuthRoute

    public data object SignUp : AuthRoute

    public data class VerifyCode(val challengeId: String) : AuthRoute

    /** The only one for a signed-in user: Settings opens it. */
    public data object DeleteAccount : AuthRoute
}
