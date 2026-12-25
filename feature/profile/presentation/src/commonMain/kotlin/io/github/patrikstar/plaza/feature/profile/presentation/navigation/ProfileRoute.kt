package io.github.patrikstar.plaza.feature.profile.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface ProfileRoute : Route {
    /** The signed-in user's own page, a tab (ADR-045). */
    public data object Profile : ProfileRoute

    /** A sheet over [Profile] that changes one [part] of it. */
    public data class EditProfile(val part: ProfilePart) : ProfileRoute, ModalRoute

    /** [Profile] opens it. */
    public data object DeleteProfile : ProfileRoute
}

/** What the profile page changes at once: a row there and a sheet. */
public enum class ProfilePart {
    Name,
    BirthDate,
    Country,
    Phone,
}
