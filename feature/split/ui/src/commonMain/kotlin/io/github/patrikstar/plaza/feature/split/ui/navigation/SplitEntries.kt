package io.github.patrikstar.plaza.feature.split.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.addexpense.AddExpenseRoute
import io.github.patrikstar.plaza.feature.split.ui.details.GroupDetailsRoute
import io.github.patrikstar.plaza.feature.split.ui.groups.GroupsRoute

/**
 * Split's Compose screens for the shell's NavDisplay (ADR-008: the feature owns its registrations).
 * Assemblers call it inside `PlazaApp(entries = { splitEntries() })`.
 *
 * Every `SplitRoute` needs an entry here — a missing one crashes at runtime ("Unknown screen"), so the SwiftUI
 * twin (`SplitDestination`) is the stricter one: there a missing case doesn't compile.
 */
public fun EntryProviderScope<Route>.splitEntries() {
    entry<SplitRoute.Groups> { GroupsRoute() }
    entry<SplitRoute.GroupDetails> { route -> GroupDetailsRoute(groupId = route.groupId) }
    // A ModalRoute: the shell shows it in a bottom sheet (ADR-018); nothing special to register here.
    entry<SplitRoute.AddExpense> { route -> AddExpenseRoute(groupId = route.groupId) }
}
