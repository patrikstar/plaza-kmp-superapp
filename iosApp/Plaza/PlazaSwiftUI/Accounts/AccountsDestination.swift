import Shared
import SwiftUI

/// Accounts' `Route → View` mapping, exhaustive like `SplitDestination`.
struct AccountsDestination: View {
    let route: any AccountsRoute

    var body: some View {
        switch onEnum(of: route) {
        case .openAccount:
            OpenAccountView(kind: .current)
        case .openSavings:
            OpenAccountView(kind: .savings)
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
