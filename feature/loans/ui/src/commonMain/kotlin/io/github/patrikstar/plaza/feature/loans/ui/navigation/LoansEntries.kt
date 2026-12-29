package io.github.patrikstar.plaza.feature.loans.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.ui.application.LoanApplicationRoute
import io.github.patrikstar.plaza.feature.loans.ui.apply.ApplyForLoanRoute
import io.github.patrikstar.plaza.feature.loans.ui.loan.LoanRoute

/** Every `LoansRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.loansEntries() {
    entry<LoansRoute.Apply> { ApplyForLoanRoute() }
    entry<LoansRoute.Application> { route -> LoanApplicationRoute(route) }
    entry<LoansRoute.Loan> { route -> LoanRoute(route) }
}
