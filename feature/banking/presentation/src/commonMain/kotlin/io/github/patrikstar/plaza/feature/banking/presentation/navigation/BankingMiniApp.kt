package io.github.patrikstar.plaza.feature.banking.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** Banking on Home (ADR-022, ADR-029). [ID] is also the key of its appearance in `bankingMiniAppAppearance`. */
public object BankingMiniApp : MiniApp {
    public const val ID: String = "banking"

    override val id: String = ID
    override val entryRoute: Route = BankingRoute.Overview
    override val order: Int = 40
}
