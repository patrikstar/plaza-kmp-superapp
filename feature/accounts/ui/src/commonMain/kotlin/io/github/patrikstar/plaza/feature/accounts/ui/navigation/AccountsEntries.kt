package io.github.patrikstar.plaza.feature.accounts.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.ui.card.CardDetailsRoute
import io.github.patrikstar.plaza.feature.accounts.ui.cardpayment.CardPaymentRoute
import io.github.patrikstar.plaza.feature.accounts.ui.closed.ClosedAccountsRoute
import io.github.patrikstar.plaza.feature.accounts.ui.history.AccountHistoryRoute
import io.github.patrikstar.plaza.feature.accounts.ui.issue.IssueCardRoute
import io.github.patrikstar.plaza.feature.accounts.ui.open.OpenAccountRoute

/** Every `AccountsRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.accountsEntries() {
    entry<AccountsRoute.OpenAccount> { OpenAccountRoute(AccountKind.Current) }
    entry<AccountsRoute.OpenSavings> { OpenAccountRoute(AccountKind.Savings) }
    entry<AccountsRoute.IssueCard> { IssueCardRoute() }
    entry<AccountsRoute.ClosedAccounts> { ClosedAccountsRoute() }
    entry<AccountsRoute.CardDetails> { route -> CardDetailsRoute(cardId = route.cardId) }
    entry<AccountsRoute.AccountHistory> { route -> AccountHistoryRoute(route) }
    entry<AccountsRoute.CardPayment> { route -> CardPaymentRoute(transactionId = route.transactionId) }
}
