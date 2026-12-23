package io.github.patrikstar.plaza.feature.applock.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.AppLockRoute
import io.github.patrikstar.plaza.feature.applock.ui.offer.LockOfferRoute
import io.github.patrikstar.plaza.feature.applock.ui.pin.EnterPinRoute
import io.github.patrikstar.plaza.feature.applock.ui.settings.LockSettingsRoute

/** Every `AppLockRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.appLockEntries() {
    entry<AppLockRoute.Offer> { LockOfferRoute() }
    entry<AppLockRoute.Settings> { LockSettingsRoute() }
    entry<AppLockRoute.EnterPin> { route -> EnterPinRoute(route.goal) }
}
