import Foundation
import Shared

extension OrderUiState {
    /// Where the money is and what comes next.
    var explanation: String {
        switch status {
        case .paid: paidText
        case .shipped:
            isMineToSell
                ? String(localized: """
                The parcel is on its way to \(personName). You get the money after they collect and confirm it.
                """)
                : String(localized: "The parcel is on its way to your locker. Plaza holds your money until you have it.")
        case .ready: readyText
        case .handedOver: handedOverText
        case .completed: completedText
        case .cancelled:
            [
                cancelledText,
                isMineToSell
                    ? String(localized: "The money went back to the buyer.")
                    : String(localized: "The money is back on your account."),
            ].joined(separator: " ")
        }
    }

    private var deadlineText: String { deadline?.longText ?? "" }

    private var paidText: String {
        switch (parcel != nil, isMineToSell) {
        case (true, true):
            String(localized: """
            \(personName) has paid, and Plaza holds the money. Put the parcel into any locker by \(deadlineText), or the \
            money goes back.
            """)
        case (true, false):
            String(localized: """
            \(personName) has to send it by \(deadlineText). Until then Plaza holds your money, and it comes back if \
            nothing happens.
            """)
        case (false, true):
            String(localized: """
            \(personName) has paid, and Plaza holds the money. Hand it over by \(deadlineText), or the money goes back.
            """)
        case (false, false):
            String(localized: """
            \(personName) has to hand it over by \(deadlineText). Until then Plaza holds your money, and it comes back if \
            nothing happens.
            """)
        }
    }

    private var readyText: String {
        let collectBy = parcel?.collectBy?.longText ?? ""
        return isMineToSell
            ? String(localized: """
            \(personName) can collect it until \(collectBy). After that it comes back to you, and the money goes back.
            """)
            : String(localized: """
            It waits in locker \(parcel?.lockerId ?? "") until \(collectBy). After that it goes back to the seller, and \
            the money to you.
            """)
    }

    private var handedOverText: String {
        if isMineToSell {
            String(localized: "You get the money when \(personName) confirms, or on \(deadlineText) at the latest.")
        } else if parcel != nil {
            String(localized: """
            You have collected the parcel from \(personName). Check it and confirm. Without an answer the money goes to \
            the seller on \(deadlineText).
            """)
        } else {
            String(localized: """
            \(personName) says you have it. Check it and confirm. Without an answer the money goes to the seller on \
            \(deadlineText).
            """)
        }
    }

    private var completedText: String {
        if isMineToSell {
            String(localized: "The money is on your account.")
        } else if endedBy == .deadline {
            String(localized: "Nobody answered in time, so \(personName) got the money.")
        } else {
            String(localized: "You have it, and \(personName) has the money.")
        }
    }

    private var cancelledText: String {
        switch endedBy {
        case .deadline, nil: String(localized: "It wasn’t handed over in time.")
        case .delivery: String(localized: "Nobody collected the parcel in time.")
        case .buyer: isMineToSell ? cancelledByPerson : cancelledByMe
        case .seller: isMineToSell ? cancelledByMe : cancelledByPerson
        }
    }

    private var cancelledByMe: String { String(localized: "You cancelled it.") }

    private var cancelledByPerson: String { String(localized: "\(personName) cancelled it.") }
}
