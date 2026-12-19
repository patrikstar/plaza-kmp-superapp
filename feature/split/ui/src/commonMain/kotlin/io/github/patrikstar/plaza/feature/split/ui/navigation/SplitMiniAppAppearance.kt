package io.github.patrikstar.plaza.feature.split.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitMiniApp
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_split
import io.github.patrikstar.plaza.feature.split.ui.resources.split_mini_app_title

/** Split's tile on Home (ADR-022); assemblers pass it to `homeEntries()`. */
public val splitMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = SplitMiniApp.ID,
    title = Res.string.split_mini_app_title,
    icon = Res.drawable.ic_split,
)
