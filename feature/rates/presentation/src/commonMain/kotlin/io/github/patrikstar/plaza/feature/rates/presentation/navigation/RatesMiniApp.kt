package io.github.patrikstar.plaza.feature.rates.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** Exchange rates among the mini-apps (ADR-022, ADR-023). [ID] is also the key of its appearance in `ratesMiniAppAppearance`. */
public object RatesMiniApp : MiniApp {
    public const val ID: String = "exchange_rates"

    override val id: String = ID
    override val entryRoute: Route = RatesRoute.Rates
    override val order: Int = 20
}
