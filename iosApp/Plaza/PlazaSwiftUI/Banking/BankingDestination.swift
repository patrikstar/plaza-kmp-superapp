import Shared
import SwiftUI

/// Banking's `Route → View` mapping, exhaustive like `SplitDestination`.
struct BankingDestination: View {
    let route: any BankingRoute

    var body: some View {
        switch onEnum(of: route) {
        case .overview:
            OverviewView()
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
        case .transfer(let transfer):
            TransferView(route: transfer)
        case .sendMoney(let sendMoney):
            SendMoneyView(route: sendMoney)
        case .paymentDetails(let paymentDetails):
            PaymentDetailsView(paymentId: paymentDetails.paymentId)
        }
    }
}
