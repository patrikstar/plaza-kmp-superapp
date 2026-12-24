import Foundation
import Shared

extension EmailError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter your email")
        case .invalidFormat: String(localized: "This doesn’t look like an email address")
        }
    }
}

extension NewPasswordError {
    func message(minLength: Int32, maxLength: Int32) -> String {
        switch self {
        case .required: String(localized: "Enter your password")
        case .tooShort: String(localized: "At least \(Int(minLength)) characters")
        case .tooLong: String(localized: "At most \(Int(maxLength)) characters")
        }
    }
}

extension PersonNameError {
    /// - Parameter required: the two names ask in their own words.
    func message(required: String, maxLength: Int32) -> String {
        switch self {
        case .required: required
        case .tooLong: String(localized: "At most \(Int(maxLength)) characters")
        }
    }
}

extension BirthDateError {
    func message(minAge: Int32) -> String {
        switch self {
        case .required: String(localized: "Pick your date of birth")
        case .inTheFuture: String(localized: "This date is in the future")
        case .tooYoung: String(localized: "You have to be at least \(Int(minAge)) years old")
        }
    }
}

extension PhoneError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter your phone number")
        case .invalidFormat:
            String(localized: "Check the number and its country code, like +380 50 123 45 67")
        }
    }
}

extension CodeError {
    var message: String {
        switch self {
        case .invalid: String(localized: "Wrong code. Check the email and try again.")
        case .expired: String(localized: "This code has expired. Send a new one.")
        case .tooManyAttempts: String(localized: "Too many wrong codes. Go back and start again.")
        }
    }
}
