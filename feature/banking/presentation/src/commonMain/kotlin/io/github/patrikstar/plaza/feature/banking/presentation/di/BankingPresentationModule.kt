package io.github.patrikstar.plaza.feature.banking.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.banking.domain.TransferBetweenAccounts
import io.github.patrikstar.plaza.feature.banking.presentation.card.CardDetailsViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.closed.ClosedAccountsViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.issue.IssueCardViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.HomeTab
import io.github.patrikstar.plaza.feature.banking.presentation.open.OpenAccountViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentDetailsViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendMoneyViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.TransferViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. Needs Split's `SplitPeopleSource` for
 * recipient suggestions (ADR-030); the assemblers' graph includes it. The main screen's `List<MiniApp>`
 * resolves to `getAll()` (ADR-041).
 */
public val bankingPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }`.
    single { HomeTab } bind AppTab::class
    factory<TransferBetweenAccounts>()
    viewModel<OverviewViewModel>()
    viewModel<OpenAccountViewModel>()
    viewModel<IssueCardViewModel>()
    viewModel<ClosedAccountsViewModel>()
    viewModel<CardDetailsViewModel>()
    viewModel<AccountHistoryViewModel>()
    viewModel<TransferViewModel>()
    viewModel<SendMoneyViewModel>()
    viewModel<PaymentDetailsViewModel>()
}
