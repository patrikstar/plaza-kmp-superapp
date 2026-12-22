package io.github.patrikstar.plaza.feature.banking.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.ui.card.CardDetailsRoute
import io.github.patrikstar.plaza.feature.banking.ui.history.AccountHistoryRoute
import io.github.patrikstar.plaza.feature.banking.ui.open.OpenAccountRoute
import io.github.patrikstar.plaza.feature.banking.ui.overview.OverviewRoute
import io.github.patrikstar.plaza.feature.banking.ui.payment.PaymentDetailsRoute
import io.github.patrikstar.plaza.feature.banking.ui.send.SendMoneyRoute
import io.github.patrikstar.plaza.feature.banking.ui.transfer.TransferRoute

/** Every `BankingRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.bankingEntries() {
    entry<BankingRoute.Overview> { OverviewRoute() }
    entry<BankingRoute.OpenAccount> { OpenAccountRoute() }
    entry<BankingRoute.CardDetails> { route -> CardDetailsRoute(cardId = route.cardId) }
    entry<BankingRoute.AccountHistory> { route -> AccountHistoryRoute(accountId = route.accountId) }
    entry<BankingRoute.Transfer> { route -> TransferRoute(route) }
    entry<BankingRoute.SendMoney> { route -> SendMoneyRoute(route) }
    entry<BankingRoute.PaymentDetails> { route -> PaymentDetailsRoute(paymentId = route.paymentId) }
}
