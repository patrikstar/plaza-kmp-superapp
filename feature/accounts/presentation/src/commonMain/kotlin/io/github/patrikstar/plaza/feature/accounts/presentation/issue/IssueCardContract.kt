package io.github.patrikstar.plaza.feature.accounts.presentation.issue

import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.domain.CardRules

/** A new card (ADR-041 Amendment 4): the account it pays from, its network and, if wanted, a name. */
public data class IssueCardUiState(
    /** Empty while loading. */
    val accounts: List<CardAccountUi> = emptyList(),
    val accountId: String? = null,
    /** Keys like `CardFace.networkKey`. */
    val networks: List<String> = CardNetwork.entries.map { it.key },
    val networkKey: String = CardNetwork.Visa.key,
    val name: String = "",
    val isNameTooLong: Boolean = false,
    val maxNameLength: Int = CardRules.MAX_NAME_LENGTH,
) {
    val canIssue: Boolean get() = accountId != null && !isNameTooLong
}

/** Names can repeat, currencies don't: both together say which account it is. */
public data class CardAccountUi(val id: String, val name: String, val currencyCode: String)

public sealed interface IssueCardIntent {
    public data class AccountSelected(val accountId: String) : IssueCardIntent

    public data class NetworkSelected(val networkKey: String) : IssueCardIntent

    public data class NameChanged(val name: String) : IssueCardIntent

    public data object IssueClicked : IssueCardIntent

    public data object CloseClicked : IssueCardIntent
}

public sealed interface IssueCardEffect
