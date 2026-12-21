package io.github.patrikstar.plaza.feature.split.presentation.navigation

/** Opens a group's chat (ADR-031). Implemented by the app graph, like [MoveExpensesToBudget]. */
public fun interface OpenGroupChat {
    public fun open(groupId: String)
}
