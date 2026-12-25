package io.github.patrikstar.plaza.feature.profile.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.Route

/** The user's own page among the tabs (ADR-045). [ID] is also the key of its appearance in `profileTabAppearance`. */
public object ProfileTab : AppTab {
    public const val ID: String = "profile"

    override val id: String = ID
    override val route: Route = ProfileRoute.Profile
    override val order: Int = 30
}
