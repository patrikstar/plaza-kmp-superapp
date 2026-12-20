package io.github.patrikstar.plaza.feature.budget.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.ui.bankimport.ImportFromBankRoute
import io.github.patrikstar.plaza.feature.budget.ui.categories.CategoriesRoute
import io.github.patrikstar.plaza.feature.budget.ui.categoryform.CategoryFormRoute
import io.github.patrikstar.plaza.feature.budget.ui.expenseform.ExpenseFormRoute
import io.github.patrikstar.plaza.feature.budget.ui.month.MonthRoute
import io.github.patrikstar.plaza.feature.budget.ui.splitimport.ImportFromSplitRoute
import io.github.patrikstar.plaza.feature.budget.ui.splitimport.PickSplitGroupRoute

/** Every `BudgetRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.budgetEntries() {
    entry<BudgetRoute.Month> { MonthRoute() }
    entry<BudgetRoute.AddExpense> { route -> ExpenseFormRoute(route) }
    entry<BudgetRoute.EditExpense> { route -> ExpenseFormRoute(route) }
    entry<BudgetRoute.Categories> { CategoriesRoute() }
    entry<BudgetRoute.AddCategory> { route -> CategoryFormRoute(route) }
    entry<BudgetRoute.EditCategory> { route -> CategoryFormRoute(route) }
    entry<BudgetRoute.PickSplitGroup> { PickSplitGroupRoute() }
    entry<BudgetRoute.ImportFromSplit> { route -> ImportFromSplitRoute(groupId = route.groupId) }
    entry<BudgetRoute.ImportFromBank> { ImportFromBankRoute() }
}
