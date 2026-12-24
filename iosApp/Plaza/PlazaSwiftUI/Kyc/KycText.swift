import Foundation
import Shared
import SwiftUI

enum KycText {
    static let sandboxNote = Text("Plaza is a demo: please don’t enter real data. A document number that ends with 0000 is rejected.")
}

extension KycStep {
    var title: String {
        switch self {
        case .personal: String(localized: "About you")
        case .document: String(localized: "Document")
        case .photos: String(localized: "Photos")
        case .address: String(localized: "Address")
        case .currency: String(localized: "First account")
        case .review: String(localized: "Check your details")
        }
    }
}

extension KycPhotoKind {
    var title: String {
        switch self {
        case .documentFront: String(localized: "Front of the document")
        case .documentBack: String(localized: "Back of the document")
        case .selfie: String(localized: "Selfie")
        }
    }
}

extension KycDocumentType {
    var title: String {
        switch self {
        case .idCard: String(localized: "ID card")
        case .passport: String(localized: "Passport")
        }
    }
}

extension KycField {
    var title: LocalizedStringKey {
        switch self {
        case .firstName: "First name"
        case .lastName: "Last name"
        case .birthDate: "Date of birth"
        case .taxNumber: "Tax number"
        case .documentType: "Type of document"
        case .documentNumber: "Document number"
        case .documentExpiresOn: "Valid until"
        case .city: "City"
        case .street: "Street and house"
        case .postalCode: "Postal code"
        case .currency: "Currency"
        }
    }
}

extension KycFieldError {
    var message: String {
        switch self {
        case .required: String(localized: "Fill in this field")
        case .tooLong: String(localized: "This is too long")
        case .notLatin: String(localized: "Only Latin letters")
        case .taxNumberFormat: String(localized: "10 digits")
        case .idCardNumberFormat: String(localized: "9 digits")
        case .passportNumberFormat: String(localized: "2 Latin letters and 6 digits")
        case .tooYoung: String(localized: "You have to be at least 18")
        case .documentExpired: String(localized: "This document has expired")
        }
    }
}
