package io.github.patrikstar.plaza.feature.banking.presentation.open

import io.github.patrikstar.plaza.feature.banking.domain.AccountRules

/** A new account (ADR-036): its name and currency. The bank gives it a card, and the first one a welcome bonus. */
public data class OpenAccountUiState(
    val name: String = "",
    val isNameTooLong: Boolean = false,
    val maxNameLength: Int = AccountRules.MAX_NAME_LENGTH,
    val currencies: List<String> = emptyList(),
    val currencyCode: String = "",
    /** As many accounts are open as there can be: another device opened the last one. */
    val isLimitReached: Boolean = false,
    val maxAccounts: Int = AccountRules.MAX_ACCOUNTS,
    val canOpen: Boolean = false,
)

public sealed interface OpenAccountIntent {
    public data class NameChanged(val name: String) : OpenAccountIntent

    public data class CurrencySelected(val currencyCode: String) : OpenAccountIntent

    public data object OpenClicked : OpenAccountIntent

    public data object CloseClicked : OpenAccountIntent
}

public sealed interface OpenAccountEffect
