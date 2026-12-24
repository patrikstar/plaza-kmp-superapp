package io.github.patrikstar.plaza.feature.banking.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.ui.overview.OverviewRoute

/**
 * Every `BankingRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen").
 *
 * @param miniApps how each mini-app looks on the main screen (ADR-041). Banking knows none of them: the assembler passes
 * them from their `ui` modules.
 */
public fun EntryProviderScope<Route>.bankingEntries(miniApps: List<MiniAppAppearance>) {
    entry<BankingRoute.Overview> { OverviewRoute(miniApps) }
}
