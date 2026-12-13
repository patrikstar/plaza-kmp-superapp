package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Split destinations (ADR-016).
 *
 * Public, not `internal` as ADR-008 planned for screens nobody else opens: the SwiftUI app maps routes to views in
 * Swift, so it must see them. Other features will still open Split only through its `api` module (when it exists).
 * Sealed: SKIE turns it into an exhaustive Swift enum (`onEnum(of:)`), so a new screen breaks the Swift build until
 * it gets a view — the iOS counterpart of a missing `entry<…>` in Compose.
 */
public sealed interface SplitRoute : Route {
    public data object Groups : SplitRoute

    /** [groupId] is a String (not `GroupId`) for the same reason as in `GroupItem`: one less type for Swift. */
    public data class GroupDetails(val groupId: String) : SplitRoute

    /** A sheet over the group (ADR-018): the form to add an expense to [groupId]. */
    public data class AddExpense(val groupId: String) : SplitRoute, ModalRoute
}
