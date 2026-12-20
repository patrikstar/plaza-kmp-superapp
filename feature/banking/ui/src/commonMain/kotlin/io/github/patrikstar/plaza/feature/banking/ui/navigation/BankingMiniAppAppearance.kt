package io.github.patrikstar.plaza.feature.banking.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingMiniApp
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.banking_mini_app_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.ic_banking

/** Banking's tile on Home (ADR-022); assemblers pass it to `homeEntries()`. */
public val bankingMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = BankingMiniApp.ID,
    title = Res.string.banking_mini_app_title,
    icon = Res.drawable.ic_banking,
)
