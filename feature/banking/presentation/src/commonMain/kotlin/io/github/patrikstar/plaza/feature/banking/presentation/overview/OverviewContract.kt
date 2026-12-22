package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.feature.banking.presentation.CardFace
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus

/** My cards and accounts. Balances are formatted. */
public data class OverviewUiState(
    val isLoading: Boolean = true,
    val cards: List<OverviewCard> = emptyList(),
    val accounts: List<AccountRow> = emptyList(),
    /** There is a currency without an account. */
    val canOpenAccount: Boolean = false,
    /** The bank opens accounts only for people it knows (ADR-037). `null` while that isn't known. */
    val identity: IdentityStatus? = null,
) {
    val canTransfer: Boolean get() = accounts.size > 1

    /** A card needs an account, so without accounts there is nothing at all. */
    val isEmpty: Boolean get() = !isLoading && accounts.isEmpty()
}

/** A card with the account it spends from. */
public data class OverviewCard(
    val face: CardFace,
    val accountName: String,
    val balance: String,
)

/** [iban] is shortened (`UA90 … 6789`); [cardCount] the cards that spend from it. */
public data class AccountRow(
    val id: String,
    val name: String,
    val iban: String,
    val balance: String,
    val currencyCode: String,
    val cardCount: Int,
)

public sealed interface OverviewIntent {
    public data class CardClicked(val cardId: String) : OverviewIntent

    public data class AccountClicked(val accountId: String) : OverviewIntent

    /** Leads to the identity check first, as long as it isn't passed. */
    public data object OpenAccountClicked : OverviewIntent

    public data object TransferClicked : OverviewIntent

    /** Money to another person (ADR-030). */
    public data object SendClicked : OverviewIntent

    public data object BackClicked : OverviewIntent
}

public sealed interface OverviewEffect
