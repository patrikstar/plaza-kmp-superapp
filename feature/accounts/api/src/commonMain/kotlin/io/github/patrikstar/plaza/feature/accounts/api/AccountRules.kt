package io.github.patrikstar.plaza.feature.accounts.api

import io.github.patrikstar.plaza.shared.kernel.Currency

/** What accounts can be opened: one of each kind in each currency (ADR-038, ADR-055). The server checks it again. */
public object AccountRules {
    public val CURRENCIES: List<Currency> = listOf(Currency.UAH, Currency.EUR, Currency.USD)
    public const val MAX_NAME_LENGTH: Int = 40

    private val DISPLAY_ORDER = listOf(Currency.EUR, Currency.USD, Currency.UAH)

    /** [accounts] as every list shows them (ADR-041): euros, dollars, hryvnias, then currencies this version doesn't know. */
    public fun inDisplayOrder(accounts: List<BankAccount>): List<BankAccount> =
        accounts.sortedBy { account ->
            DISPLAY_ORDER.indexOf(account.currency).takeIf { it >= 0 } ?: DISPLAY_ORDER.size
        }

    /** The currencies left for a current account, given those that are open. */
    public fun currenciesLeft(accounts: List<BankAccount>): List<Currency> =
        CURRENCIES - accounts.map { it.currency }.toSet()

    /** The currencies left for savings: those with a current account, as [accounts] has them, and no savings yet. */
    public fun savingsCurrenciesLeft(accounts: List<BankAccount>, savings: List<SavingsAccount>): List<Currency> =
        CURRENCIES.filter { currency ->
            accounts.any { it.currency == currency } && savings.none { it.account.currency == currency }
        }

    /** Trimmed; `null` when blank or longer than [MAX_NAME_LENGTH]. */
    public fun normalizeName(input: String): String? =
        input.trim().takeIf { it.isNotEmpty() && it.length <= MAX_NAME_LENGTH }
}
