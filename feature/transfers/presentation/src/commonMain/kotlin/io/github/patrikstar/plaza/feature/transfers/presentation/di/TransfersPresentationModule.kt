package io.github.patrikstar.plaza.feature.transfers.presentation.di

import io.github.patrikstar.plaza.feature.transfers.domain.TransferBetweenAccounts
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentDetailsViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.send.SendMoneyViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.TransferViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. Needs `AccountsSource` from Accounts. */
public val transfersPresentationModule: Module = module {
    factory<TransferBetweenAccounts>()
    viewModel<TransferViewModel>()
    viewModel<SendMoneyViewModel>()
    viewModel<PaymentDetailsViewModel>()
    viewModel<PersonTransferViewModel>()
}
