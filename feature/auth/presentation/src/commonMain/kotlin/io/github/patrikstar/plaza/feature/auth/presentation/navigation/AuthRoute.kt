package io.github.patrikstar.plaza.feature.auth.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface AuthRoute : Route {
    /** Where the signed-out app starts: log in, sign up, or change the settings. */
    public data object Intro : AuthRoute

    public data object SignIn : AuthRoute

    public data object SignUp : AuthRoute

    /** @property isNewAccount the code completes a sign-up, not a sign-in. */
    public data class VerifyCode(val challengeId: String, val isNewAccount: Boolean = false) : AuthRoute

    /** The only one for a signed-in user: Settings opens it. */
    public data object DeleteAccount : AuthRoute
}
