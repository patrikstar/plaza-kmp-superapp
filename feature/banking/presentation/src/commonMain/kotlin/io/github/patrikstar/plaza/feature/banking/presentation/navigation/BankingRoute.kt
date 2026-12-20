package io.github.patrikstar.plaza.feature.banking.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface BankingRoute : Route {
    /** Banking's start screen: my cards and accounts. */
    public data object Overview : BankingRoute

    public data class CardDetails(val cardId: String) : BankingRoute

    /** One account's balance and its paged history (ADR-029). */
    public data class AccountHistory(val accountId: String) : BankingRoute

    /** A transfer between my own accounts, from [fromAccountId] (`null`: the first account). */
    public data class Transfer(val fromAccountId: String? = null) : BankingRoute, ModalRoute
}
