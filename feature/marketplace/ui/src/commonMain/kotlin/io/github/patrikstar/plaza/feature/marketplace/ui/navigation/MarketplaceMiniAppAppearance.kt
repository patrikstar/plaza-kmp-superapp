package io.github.patrikstar.plaza.feature.marketplace.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceMiniApp
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_marketplace
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.marketplace_title

/** The marketplace's icon on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val marketplaceMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = MarketplaceMiniApp.ID,
    title = Res.string.marketplace_title,
    icon = Res.drawable.ic_marketplace,
    tint = PlazaTint.Indigo,
)
