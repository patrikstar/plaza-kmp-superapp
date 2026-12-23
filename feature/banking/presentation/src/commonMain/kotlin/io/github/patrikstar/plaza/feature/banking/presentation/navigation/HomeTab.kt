package io.github.patrikstar.plaza.feature.banking.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.Route

/** Banking is the first tab (ADR-041, ADR-045). [ID] is also the key of its appearance in `homeTabAppearance`. */
public object HomeTab : AppTab {
    public const val ID: String = "home"

    override val id: String = ID
    override val route: Route = BankingRoute.Overview
    override val order: Int = 10
}
