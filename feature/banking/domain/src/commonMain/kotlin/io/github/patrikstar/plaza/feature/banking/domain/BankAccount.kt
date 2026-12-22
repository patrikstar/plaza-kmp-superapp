package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

public data class AccountId(val value: String)

/**
 * A bank account in one currency (ADR-029). The server calculates [balance], the sum of the account's ledger (ADR-036);
 * it is never negative: a transfer that would overdraw it is refused.
 */
public data class BankAccount(
    val id: AccountId,
    val name: String,
    val iban: String,
    val balance: Money,
) {
    val currency: Currency get() = balance.currency
}
