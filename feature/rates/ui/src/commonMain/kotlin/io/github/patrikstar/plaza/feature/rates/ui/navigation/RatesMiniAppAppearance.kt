package io.github.patrikstar.plaza.feature.rates.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesMiniApp
import io.github.patrikstar.plaza.feature.rates.ui.resources.Res
import io.github.patrikstar.plaza.feature.rates.ui.resources.ic_exchange_rates
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_mini_app_title

/** Exchange rates' tile on Home (ADR-022); assemblers pass it to `homeEntries()`. */
public val ratesMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = RatesMiniApp.ID,
    title = Res.string.rates_mini_app_title,
    icon = Res.drawable.ic_exchange_rates,
)
