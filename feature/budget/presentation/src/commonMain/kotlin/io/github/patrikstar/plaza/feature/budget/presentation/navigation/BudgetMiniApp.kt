package io.github.patrikstar.plaza.feature.budget.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** Budget among the mini-apps (ADR-022, ADR-026). [ID] is also the key of its appearance in `budgetMiniAppAppearance`. */
public object BudgetMiniApp : MiniApp {
    public const val ID: String = "budget"

    override val id: String = ID
    override val entryRoute: Route = BudgetRoute.Month
    override val order: Int = 30
}
