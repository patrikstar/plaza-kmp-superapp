package io.github.patrikstar.plaza.feature.subscriptions.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.ui.form.SubscriptionFormRoute
import io.github.patrikstar.plaza.feature.subscriptions.ui.list.SubscriptionListRoute
import io.github.patrikstar.plaza.feature.subscriptions.ui.services.ServicesRoute

/** Every `SubscriptionsRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.subscriptionsEntries() {
    entry<SubscriptionsRoute.List> { SubscriptionListRoute() }
    entry<SubscriptionsRoute.Services> { ServicesRoute() }
    entry<SubscriptionsRoute.Form> { route -> SubscriptionFormRoute(route) }
}
