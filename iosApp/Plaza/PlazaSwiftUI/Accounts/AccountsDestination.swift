import Shared
import SwiftUI

/// Accounts' `Route → View` mapping, exhaustive like `SplitDestination`.
struct AccountsDestination: View {
    let route: any AccountsRoute

    var body: some View {
        switch onEnum(of: route) {
        case .openAccount:
            OpenAccountView()
        case .issueCard:
            IssueCardView()
        case .closedAccounts:
            ClosedAccountsView()
        case .cardDetails(let cardDetails):
            CardDetailsView(cardId: cardDetails.cardId)
        case .accountHistory(let accountHistory):
            AccountHistoryView(route: accountHistory)
        case .cardPayment:
            // Nothing in SwiftUI opens it before this client gets the sheet of ADR-054.
            EmptyView()
        }
    }
}
