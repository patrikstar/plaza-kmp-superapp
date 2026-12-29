package io.github.patrikstar.plaza.feature.accounts.api

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * The screens of accounts and cards. Here and not in `presentation`: other features open them (ADR-047).
 *
 * Public and sealed, so SKIE makes an exhaustive Swift enum and a new screen without a view breaks the Swift build
 * (ADR-008).
 */
public sealed interface AccountsRoute : Route {
    /** A new account of mine (ADR-036). */
    public data object OpenAccount : AccountsRoute, ModalRoute

    /** New savings, next to a current account of mine (ADR-055). */
    public data object OpenSavings : AccountsRoute, ModalRoute

    /** One more card for an account of mine (ADR-041 Amendment 4). */
    public data object IssueCard : AccountsRoute, ModalRoute

    /** Accounts I closed; each still has its history. */
    public data object ClosedAccounts : AccountsRoute

    public data class CardDetails(val cardId: String) : AccountsRoute

    /** One account's balance and its paged history (ADR-029); with a [cardId] only what that card of the account paid. */
    public data class AccountHistory(val accountId: String, val cardId: String? = null) : AccountsRoute

    /** What a card paid: a line of the ledger, which can be split with a group from here (ADR-054). */
    public data class CardPayment(val transactionId: String) : AccountsRoute, ModalRoute
}
