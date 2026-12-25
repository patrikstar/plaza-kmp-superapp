package io.github.patrikstar.plaza.feature.marketplace.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * The marketplace among the mini-apps (ADR-022, ADR-050). [ID] is also the key of its appearance in
 * `marketplaceMiniAppAppearance`.
 */
public object MarketplaceMiniApp : MiniApp {
    public const val ID: String = "marketplace"

    override val id: String = ID
    override val entryRoute: Route = MarketplaceRoute.Feed
    override val order: Int = 50
}
