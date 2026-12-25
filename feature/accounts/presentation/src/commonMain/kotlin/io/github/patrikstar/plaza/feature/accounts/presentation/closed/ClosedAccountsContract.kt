package io.github.patrikstar.plaza.feature.accounts.presentation.closed

import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem

/** The last closed first. */
public data class ClosedAccountsUiState(
    val isLoading: Boolean = true,
    val accounts: List<ClosedAccountUi> = emptyList(),
)

/** [iban] is shortened (`UA90 … 6789`): accounts can share a name and a currency. */
public data class ClosedAccountUi(
    val id: String,
    val name: String,
    val iban: String,
    val currencyCode: String,
    val closedOn: HistoryItem.DayHeader,
)

public sealed interface ClosedAccountsIntent {
    /** Opens its history. */
    public data class AccountClicked(val id: String) : ClosedAccountsIntent

    public data object BackClicked : ClosedAccountsIntent
}

public sealed interface ClosedAccountsEffect
