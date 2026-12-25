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
        case .withPerson(let person):
            PersonTransferView(
                target: PersonTransfer(personId: person.personId, personName: person.personName, requestId: nil, held: nil)
            )
        case .payRequest(let request):
            PersonTransferView(
                target: PersonTransfer(
                    personId: request.personId, personName: request.personName, requestId: request.transferId, held: nil
                )
            )
        case .payHeld(let purchase):
            PersonTransferView(
                target: PersonTransfer(
                    personId: purchase.personId, personName: purchase.personName, requestId: nil, held: purchase
                )
            )
        }
    }
}
