package io.github.patrikstar.plaza.feature.profile.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileTab
import io.github.patrikstar.plaza.feature.profile.ui.resources.Res
import io.github.patrikstar.plaza.feature.profile.ui.resources.ic_person
import io.github.patrikstar.plaza.feature.profile.ui.resources.profile_title

/** The user's own page in the bar at the bottom (ADR-045); assemblers pass it to `PlazaApp()`. */
public val profileTabAppearance: TabAppearance = TabAppearance(
    id = ProfileTab.ID,
    title = Res.string.profile_title,
    icon = Res.drawable.ic_person,
)
