package io.github.patrikstar.plaza.feature.auth.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountTab
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_tab_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.ic_person

/** The user's own page in the bar at the bottom (ADR-045); assemblers pass it to `PlazaApp()`. */
public val accountTabAppearance: TabAppearance = TabAppearance(
    id = AccountTab.ID,
    title = Res.string.account_tab_title,
    icon = Res.drawable.ic_person,
)
