package io.github.patrikstar.plaza.feature.auth.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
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

    public data class VerifyCode(val challengeId: String, val purpose: CodePurpose) : AuthRoute

    /**
     * The first step of a reset (ADR-043).
     *
     * @property email what was typed at sign-in, to start with.
     */
    public data class ForgotPassword(val email: String) : AuthRoute

    /**
     * The last step of a reset, after the right code of [challengeId].
     *
     * @property email whose password it is.
     */
    public data class NewPassword(val challengeId: String, val email: String) : AuthRoute

    /** The signed-in user's own page, a tab (ADR-045). */
    public data object Account : AuthRoute

    /** A sheet over [Account] that changes one [part] of the profile. */
    public data class EditProfile(val part: ProfilePart) : AuthRoute, ModalRoute

    /** [Account] opens it. */
    public data object DeleteAccount : AuthRoute
}

/** What the account page changes at once: a row there and a sheet. */
public enum class ProfilePart {
    Name,
    BirthDate,
    Country,
    Phone,
}

/** What the code from the email is for. */
public enum class CodePurpose {
    SignIn,
    SignUp,
    PasswordReset,
}
