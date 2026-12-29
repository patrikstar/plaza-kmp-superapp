package io.github.patrikstar.plaza.feature.accounts.presentation.open

import io.github.patrikstar.plaza.feature.accounts.api.AccountRules

/**
 * A new account (ADR-036): its name and currency. The first one gets a welcome bonus.
 *
 * @property isSavings savings instead (ADR-055), which have a [rate].
 */
public data class OpenAccountUiState(
    val isSavings: Boolean = false,
    val name: String = "",
    val isNameTooLong: Boolean = false,
    val maxNameLength: Int = AccountRules.MAX_NAME_LENGTH,
    /** Those without such an account, and for savings with a current one; empty while loading. */
    val currencies: List<String> = emptyList(),
    val currencyCode: String = "",
    /** Another device has just opened an account in this currency. */
    val isCurrencyTaken: Boolean = false,
    /** A year, in the chosen currency (`10%`); `null` for a current account and while loading. */
    val rate: String? = null,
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
