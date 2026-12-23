package io.github.patrikstar.plaza.feature.settings.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.Route

/** Settings is the last tab (ADR-045). [ID] is also the key of its appearance in `settingsTabAppearance`. */
public object SettingsTab : AppTab {
    public const val ID: String = "settings"

    override val id: String = ID
    override val route: Route = SettingsRoute.Settings
    override val order: Int = 40
}
