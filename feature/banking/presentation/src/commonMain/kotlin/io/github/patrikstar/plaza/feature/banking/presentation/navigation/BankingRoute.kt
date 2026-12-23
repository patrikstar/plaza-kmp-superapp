package io.github.patrikstar.plaza.feature.banking.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface BankingRoute : Route {
    /** The app's main screen: my accounts and cards, and the mini-apps (ADR-041). */
    public data object Overview : BankingRoute

    /** A new account of mine (ADR-036). */
    public data object OpenAccount : BankingRoute, ModalRoute

    /** One more card for an account of mine (ADR-041 Amendment 4). */
    public data object IssueCard : BankingRoute, ModalRoute

    /** Accounts I closed; each still has its history. */
    public data object ClosedAccounts : BankingRoute

    public data class CardDetails(val cardId: String) : BankingRoute

    /** One account's balance and its paged history (ADR-029); with a [cardId] only what that card of the account paid. */
    public data class AccountHistory(val accountId: String, val cardId: String? = null) : BankingRoute

    /** A transfer between my own accounts, from [fromAccountId] (`null`: the first account). */
    public data class Transfer(val fromAccountId: String? = null) : BankingRoute, ModalRoute

    /**
     * Money to another person (ADR-030). Empty from Banking itself; another mini-app fills it in: Split pays a debt
     * with [recipientName], a fixed [amount], a [purpose] to show and a [reference] it is told about on completion; Chat
     * also knows the [recipientAccount] of some people (an IBAN or a card number, ADR-031).
     */
    public data class SendMoney(
        val recipientName: String? = null,
        val recipientAccount: String? = null,
        val amount: FixedAmount? = null,
        val purpose: String? = null,
        val reference: String? = null,
        val fromAccountId: String? = null,
    ) : BankingRoute

    /** A payment to another person and its status, which follows the recipient's bank. */
    public data class PaymentDetails(val paymentId: String) : BankingRoute
}

/** An amount that can't be changed on the send screen, as plain values: routes stay simple to save and to map. */
public data class FixedAmount(
    val minor: Long,
    val currencyCode: String,
    val fractionDigits: Int,
)
