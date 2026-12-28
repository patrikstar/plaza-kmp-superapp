package io.github.patrikstar.plaza.feature.accounts.presentation.di

import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment.CardPaymentViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountsViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.IssueCardViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.open.OpenAccountViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. Needs `Today`, `OpenTransfers`, `OpenBank` and
 * `OpenSplit` from the app graph.
 */
public val accountsPresentationModule: Module = module {
    viewModel<OpenAccountViewModel>()
    viewModel<IssueCardViewModel>()
    viewModel<ClosedAccountsViewModel>()
    viewModel<CardDetailsViewModel>()
    viewModel<AccountHistoryViewModel>()
    viewModel<CardPaymentViewModel>()
}
