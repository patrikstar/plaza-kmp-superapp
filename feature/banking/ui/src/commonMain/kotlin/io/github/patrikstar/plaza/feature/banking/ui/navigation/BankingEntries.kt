package io.github.patrikstar.plaza.feature.banking.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.ui.card.CardDetailsRoute
import io.github.patrikstar.plaza.feature.banking.ui.closed.ClosedAccountsRoute
import io.github.patrikstar.plaza.feature.banking.ui.history.AccountHistoryRoute
import io.github.patrikstar.plaza.feature.banking.ui.issue.IssueCardRoute
import io.github.patrikstar.plaza.feature.banking.ui.open.OpenAccountRoute
import io.github.patrikstar.plaza.feature.banking.ui.overview.OverviewRoute
import io.github.patrikstar.plaza.feature.banking.ui.payment.PaymentDetailsRoute
import io.github.patrikstar.plaza.feature.banking.ui.send.SendMoneyRoute
import io.github.patrikstar.plaza.feature.banking.ui.transfer.TransferRoute

/**
 * Every `BankingRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen").
 *
 * @param miniApps how each mini-app looks on the main screen (ADR-041). Banking knows none of them: the assembler passes
 * them from their `ui` modules.
 */
public fun EntryProviderScope<Route>.bankingEntries(miniApps: List<MiniAppAppearance>) {
    entry<BankingRoute.Overview> { OverviewRoute(miniApps) }
    entry<BankingRoute.OpenAccount> { OpenAccountRoute() }
    entry<BankingRoute.IssueCard> { IssueCardRoute() }
    entry<BankingRoute.ClosedAccounts> { ClosedAccountsRoute() }
    entry<BankingRoute.CardDetails> { route -> CardDetailsRoute(cardId = route.cardId) }
    entry<BankingRoute.AccountHistory> { route -> AccountHistoryRoute(route) }
    entry<BankingRoute.Transfer> { route -> TransferRoute(route) }
    entry<BankingRoute.SendMoney> { route -> SendMoneyRoute(route) }
    entry<BankingRoute.PaymentDetails> { route -> PaymentDetailsRoute(paymentId = route.paymentId) }
}
