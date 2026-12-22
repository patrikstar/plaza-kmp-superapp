package io.github.patrikstar.plaza.feature.banking.presentation.open

import io.github.patrikstar.plaza.feature.banking.domain.AccountRules

/** A new account (ADR-036): its name and currency. The bank gives it a card, and the first one a welcome bonus. */
public data class OpenAccountUiState(
    val name: String = "",
    val isNameTooLong: Boolean = false,
    val maxNameLength: Int = AccountRules.MAX_NAME_LENGTH,
    /** Those without an account; empty while loading. */
    val currencies: List<String> = emptyList(),
    val currencyCode: String = "",
    /** Another device has just opened an account in this currency. */
    val isCurrencyTaken: Boolean = false,
) {
    val canOpen: Boolean get() = currencyCode in currencies && !isCurrencyTaken &&
        AccountRules.normalizeName(name) != null
}

public sealed interface OpenAccountIntent {
    public data class NameChanged(val name: String) : OpenAccountIntent

    public data class CurrencySelected(val currencyCode: String) : OpenAccountIntent

    public data object OpenClicked : OpenAccountIntent

    public data object CloseClicked : OpenAccountIntent
}

public sealed interface OpenAccountEffect
