package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.feature.banking.presentation.CardFace
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus

/** My cards and accounts, and the mini-apps between them (ADR-041). Balances are formatted. */
public data class OverviewUiState(
    val isLoading: Boolean = true,
    /** The full name; `null` for the moment until it is read from the device. */
    val userName: String? = null,
    val partOfDay: PartOfDay = PartOfDay.Morning,
    /** There from the start: they don't wait for the bank. */
    val miniApps: List<MiniAppItem> = emptyList(),
    val cards: List<OverviewCard> = emptyList(),
    val accounts: List<AccountRow> = emptyList(),
    /** The newest over all accounts; empty while there are none, or they aren't read yet. */
    val recent: List<RecentTransaction> = emptyList(),
    /** There is a currency without an account. */
    val canOpenAccount: Boolean = false,
    /** The bank opens accounts only for people it knows (ADR-037). `null` while that isn't known. */
    val identity: IdentityStatus? = null,
) {
    /** How the app addresses the user. */
    val firstName: String? get() = userName?.trim()?.substringBefore(' ')

    val canTransfer: Boolean get() = accounts.size > 1

    /** A card needs an account, so without accounts there is nothing at all. */
    val isEmpty: Boolean get() = !isLoading && accounts.isEmpty()
}

/**
 * [id] is `MiniApp.id`: each UI looks up the title and the icon by it. [badge]: the mini-app's `MiniAppBadge`, `0` for
 * none.
 */
public data class MiniAppItem(val id: String, val badge: Int = 0)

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

/** A line of the ledger on the main screen, with its [day]: there are no day headers here. */
public data class RecentTransaction(
    val accountId: String,
    val day: HistoryItem.DayHeader,
    val transaction: HistoryItem.Transaction,
)

public sealed interface OverviewIntent {
    /** The screen is in front of the user again, maybe at another time of the day. */
    public data object Resumed : OverviewIntent

    public data class CardClicked(val cardId: String) : OverviewIntent

    public data class AccountClicked(val accountId: String) : OverviewIntent

    /** Opens the payment to a person, or else the account's history. */
    public data class RecentClicked(val transactionId: String) : OverviewIntent

    /** Leads to the identity check first, as long as it isn't passed. */
    public data object OpenAccountClicked : OverviewIntent

    public data object TransferClicked : OverviewIntent

    /** Money to another person (ADR-030). */
    public data object SendClicked : OverviewIntent

    public data class MiniAppClicked(val id: String) : OverviewIntent

    public data object SettingsClicked : OverviewIntent
}

public sealed interface OverviewEffect
