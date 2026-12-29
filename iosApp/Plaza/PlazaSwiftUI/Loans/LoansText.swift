import Foundation
import Shared

/// Words shared by the screens of loans — twin of Compose `LoansText.kt`.
extension LoanRejectionUi {
    var text: String {
        switch self {
        case .overdueLoan: String(localized: "Another loan has an overdue payment. Pay it, and then apply again.")
        case .notWorking: String(localized: "The bank lends only to people with a steady income.")
        case .incomeTooLow: String(localized: "The income is too low for a loan like this.")
        case .accountClosed: String(localized: "The account for the money is closed.")
        case .other: String(localized: "The bank didn’t approve the application.")
        }
    }
}

extension LoanEmploymentUi {
    var text: String {
        switch self {
        case .employed: String(localized: "Employed")
        case .selfEmployed: String(localized: "Self-employed")
        case .retired: String(localized: "Retired")
        case .student: String(localized: "Student")
        case .notWorking: String(localized: "Not working")
        }
    }
}

func monthsText(_ months: Int32) -> String { String(localized: "\(Int(months)) months") }
