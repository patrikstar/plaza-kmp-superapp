package io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/** Public and sealed for the SwiftUI app, like the other features' routes (ADR-008). */
public sealed interface SubscriptionsRoute : Route {
    /** The start screen: what I pay for, what it adds up to, and what is next. */
    public data object List : SubscriptionsRoute

    /** The catalogue to choose from. */
    public data object Services : SubscriptionsRoute

    /**
     * @property subscriptionId the one to change; `null` for a new one.
     * @property serviceId of the catalogue, for a new one; `null` when it is added by hand.
     * @property name what a new one added by hand starts with.
     */
    public data class Form(
        val subscriptionId: String? = null,
        val serviceId: String? = null,
        val name: String = "",
    ) : SubscriptionsRoute
}
