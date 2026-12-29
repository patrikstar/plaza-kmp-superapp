package io.github.patrikstar.plaza.feature.loans.presentation.di

import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. Needs `AccountsSource` from Accounts. */
public val loansPresentationModule: Module = module {
    viewModel<ApplyForLoanViewModel>()
    viewModel<LoanApplicationViewModel>()
    viewModel<LoanViewModel>()
}
