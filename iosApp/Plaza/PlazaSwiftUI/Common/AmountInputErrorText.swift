import Foundation
import Shared

/// Copy of the shared amount errors: every money field shows the same (twin of Compose `PlazaStrings.amountInputError`).
extension AmountInputError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter an amount")
        case .invalidFormat: String(localized: "Enter a number, e.g. 12,50")
        case .tooManyFractionDigits: String(localized: "Too many digits after the decimal separator")
        case .notPositive: String(localized: "The amount must be greater than zero")
        case .tooLarge: String(localized: "The amount is too large")
        }
    }
}
