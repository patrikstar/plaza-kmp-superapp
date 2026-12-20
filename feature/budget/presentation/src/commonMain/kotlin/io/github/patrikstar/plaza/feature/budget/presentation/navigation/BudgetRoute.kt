package io.github.patrikstar.plaza.feature.budget.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface BudgetRoute : Route {
    /** The budget's start screen: one month's spending. */
    public data object Month : BudgetRoute

    /** Both open the expense form; the route is its ViewModel's parameter. */
    public sealed interface ExpenseForm : BudgetRoute, ModalRoute

    /** A new expense, dated today. */
    public data object AddExpense : ExpenseForm

    public data class EditExpense(val expenseId: Long) : ExpenseForm

    public data object Categories : BudgetRoute

    /** Both open the category form; the route is its ViewModel's parameter. */
    public sealed interface CategoryForm : BudgetRoute, ModalRoute

    public data object AddCategory : CategoryForm

    public data class EditCategory(val categoryId: Long) : CategoryForm

    /** Picks the Split group to import from. */
    public data object PickSplitGroup : BudgetRoute, ModalRoute

    /** My shares of a Split group's expenses, to pick and import (ADR-026). Split's "Move to Budget" opens it too. */
    public data class ImportFromSplit(val groupId: String) : BudgetRoute

    /** Card payments of the last 30 days, to pick and import (ADR-029). */
    public data object ImportFromBank : BudgetRoute
}
