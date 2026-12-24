package io.github.patrikstar.plaza.feature.budget.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.feature.budget.domain.ImportCardPayments
import io.github.patrikstar.plaza.feature.budget.domain.ImportSplitExpenses
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoriesViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.categoryform.CategoryFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.month.MonthViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetMiniApp
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.PickSplitGroupViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. Needs Split's `SplitExpensesSource`,
 * Banking's `CardPaymentsSource` and Exchange rates' `ExchangeRateSource` (ADR-026, ADR-029); the assemblers' graph
 * includes those features.
 */
public val budgetPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { BudgetMiniApp } bind MiniApp::class
    factory<ImportSplitExpenses>()
    factory<ImportCardPayments>()
    viewModel<MonthViewModel>()
    viewModel<BudgetExpenseFormViewModel>()
    viewModel<CategoriesViewModel>()
    viewModel<CategoryFormViewModel>()
    viewModel<PickSplitGroupViewModel>()
    viewModel<ImportFromSplitViewModel>()
    viewModel<ImportFromBankViewModel>()
}
