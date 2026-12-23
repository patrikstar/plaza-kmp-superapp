package io.github.patrikstar.plaza.feature.banking.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.HomeTab
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.home_tab_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.ic_home

/** Banking in the bar at the bottom (ADR-045); assemblers pass it to `PlazaApp()`. */
public val homeTabAppearance: TabAppearance = TabAppearance(
    id = HomeTab.ID,
    title = Res.string.home_tab_title,
    icon = Res.drawable.ic_home,
)
