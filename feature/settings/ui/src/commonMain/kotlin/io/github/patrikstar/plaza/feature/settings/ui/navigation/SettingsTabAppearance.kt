package io.github.patrikstar.plaza.feature.settings.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsTab
import io.github.patrikstar.plaza.feature.settings.ui.resources.Res
import io.github.patrikstar.plaza.feature.settings.ui.resources.ic_settings
import io.github.patrikstar.plaza.feature.settings.ui.resources.settings_title

/** Settings in the bar at the bottom (ADR-045); assemblers pass it to `PlazaApp()`. */
public val settingsTabAppearance: TabAppearance = TabAppearance(
    id = SettingsTab.ID,
    title = Res.string.settings_title,
    icon = Res.drawable.ic_settings,
)
