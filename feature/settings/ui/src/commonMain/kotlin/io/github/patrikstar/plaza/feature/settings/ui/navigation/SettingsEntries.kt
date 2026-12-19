package io.github.patrikstar.plaza.feature.settings.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import io.github.patrikstar.plaza.feature.settings.ui.settings.SettingsRoute as SettingsScreenRoute

/** Every `SettingsRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.settingsEntries() {
    entry<SettingsRoute.Settings> { SettingsScreenRoute() }
}
