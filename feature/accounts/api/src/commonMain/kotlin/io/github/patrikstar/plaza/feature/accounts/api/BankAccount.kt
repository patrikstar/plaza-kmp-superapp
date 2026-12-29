package io.github.patrikstar.plaza.feature.accounts.api

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate

public data class AccountId(val value: String)

/**
 * A bank account in one currency (ADR-029). The server calculates [balance], the sum of the account's ledger (ADR-036);
 * it is never negative: a transfer that would overdraw it is refused.
 *
 * @property closedOn `null` while it is open. A closed account is empty and has no cards; its history stays.
 * @property kind only [AccountKind.Current] has cards, and pays and is paid by others.
 */
public data class BankAccount(
    val id: AccountId,
    val name: String,
    val iban: String,
    val balance: Money,
    val closedOn: LocalDate? = null,
    val kind: AccountKind = AccountKind.Current,
) {
    val currency: Currency get() = balance.currency
}

/** [key] is stored: never renamed once released. */
public enum class AccountKind(public val key: String) {
    /** For everyday money. */
    Current("current"),

    /** Earns interest (ADR-055). */
    Savings("savings"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): AccountKind? = entries.firstOrNull { it.key == key }
    }
}

/**
 * An open savings account (ADR-055).
 *
 * @property rateBasisPoints what it earns a year, in hundredths of a percent.
 * @property earned the interest of this month, up to today.
 * @property paidOn when [earned] and the rest of the month come to the account.
 */
public data class SavingsAccount(
    val account: BankAccount,
    val rateBasisPoints: Int,
    val earned: Money,
    val paidOn: LocalDate,
)
