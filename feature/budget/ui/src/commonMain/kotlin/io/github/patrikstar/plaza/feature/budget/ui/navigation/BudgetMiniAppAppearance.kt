package io.github.patrikstar.plaza.feature.budget.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetMiniApp
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.budget_mini_app_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.ic_budget

/** Budget's tile on Home (ADR-022); assemblers pass it to `homeEntries()`. */
public val budgetMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = BudgetMiniApp.ID,
    title = Res.string.budget_mini_app_title,
    icon = Res.drawable.ic_budget,
)
