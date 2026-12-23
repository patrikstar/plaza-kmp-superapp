package io.github.patrikstar.plaza.feature.split.presentation.navigation

/**
 * Opens Budget's import of my shares of a group's expenses (ADR-026). Split knows no other feature (ADR-004,
 * ADR-022): the app graph implements this, as it does `OpenSettings` for Banking.
 */
public fun interface MoveExpensesToBudget {
    public fun open(groupId: String)
}
