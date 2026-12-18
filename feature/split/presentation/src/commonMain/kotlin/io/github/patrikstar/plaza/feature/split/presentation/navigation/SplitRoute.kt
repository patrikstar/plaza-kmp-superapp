package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface SplitRoute : Route {
    public data object Groups : SplitRoute

    public data class GroupDetails(val groupId: String) : SplitRoute

    public data class AddExpense(val groupId: String) : SplitRoute, ModalRoute

    public data object CreateGroup : SplitRoute, ModalRoute

    public data class AddMember(val groupId: String) : SplitRoute, ModalRoute
}
