package io.github.patrikstar.plaza.feature.home.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.home.ui.home.HomeRoute as HomeScreenRoute

/**
 * Home knows no mini-app (ADR-022): the assembler passes each mini-app's [appearances] from its `ui` module, the
 * same way it passes the screen entries.
 */
public fun EntryProviderScope<Route>.homeEntries(appearances: List<MiniAppAppearance>) {
    entry<HomeRoute.Home> { HomeScreenRoute(appearances) }
}
