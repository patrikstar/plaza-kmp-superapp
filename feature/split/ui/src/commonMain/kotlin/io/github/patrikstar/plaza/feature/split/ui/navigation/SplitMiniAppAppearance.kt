package io.github.patrikstar.plaza.feature.split.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitMiniApp
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_split
import io.github.patrikstar.plaza.feature.split.ui.resources.split_mini_app_title

/** Split's icon on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val splitMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = SplitMiniApp.ID,
    title = Res.string.split_mini_app_title,
    icon = Res.drawable.ic_split,
    tint = PlazaTint.Coral,
)
