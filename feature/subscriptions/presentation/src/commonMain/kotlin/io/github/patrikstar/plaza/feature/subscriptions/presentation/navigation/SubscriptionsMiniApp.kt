package io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Subscriptions among the mini-apps (ADR-022, ADR-052). [ID] is also the key of its appearance in
 * `subscriptionsMiniAppAppearance`.
 */
public object SubscriptionsMiniApp : MiniApp {
    public const val ID: String = "subscriptions"

    override val id: String = ID
    override val entryRoute: Route = SubscriptionsRoute.List
    override val order: Int = 55
}
