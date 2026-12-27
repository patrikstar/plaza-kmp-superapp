package io.github.patrikstar.plaza.feature.transfers.presentation.transfer

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount

internal fun BankAccount.toOption(moneyFormatter: MoneyFormatter) = AccountOption(
    id = id.value,
    name = name,
    balance = moneyFormatter.formatAbsolute(balance),
    currencyCode = currency.code,
)
