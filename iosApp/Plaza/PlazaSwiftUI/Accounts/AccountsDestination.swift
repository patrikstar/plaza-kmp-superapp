import Shared
import SwiftUI

/// Accounts' `Route → View` mapping, exhaustive like `SplitDestination`.
struct AccountsDestination: View {
    let route: any AccountsRoute

    var body: some View {
        switch onEnum(of: route) {
        case .openAccount:
            OpenAccountView()
        case .openSavings:
            // Nothing leads there yet: savings come to this app with loans (ADR-055).
            EmptyView()
        case .issueCard:
            IssueCardView()
        case .closedAccounts:
            ClosedAccountsView()
        case .cardDetails(let cardDetails):
            CardDetailsView(cardId: cardDetails.cardId)
        case .accountHistory(let accountHistory):
            AccountHistoryView(route: accountHistory)
        case .cardPayment(let cardPayment):
            CardPaymentView(transactionId: cardPayment.transactionId)
        }
    }
}
