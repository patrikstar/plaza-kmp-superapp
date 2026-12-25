import Shared
import SwiftUI

/// Transfers' `Route → View` mapping, exhaustive like `SplitDestination`.
struct TransfersDestination: View {
    let route: any TransfersRoute

    var body: some View {
        switch onEnum(of: route) {
        case .betweenAccounts(let betweenAccounts):
            TransferView(route: betweenAccounts)
        case .sendMoney(let sendMoney):
            SendMoneyView(route: sendMoney)
        case .paymentDetails(let paymentDetails):
            PaymentDetailsView(paymentId: paymentDetails.paymentId)
        case .withPerson, .payRequest:
            // Android first (ADR-047): the chat shows no button that leads here yet.
            let _ = assertionFailure("No screen for \(route)")
        }
    }
}
