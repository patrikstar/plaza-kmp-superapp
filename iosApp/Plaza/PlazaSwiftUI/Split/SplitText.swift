import Foundation
import Shared

/// Copy that several Split screens share.
extension PersonUi {
    /// "You" for me, the name for anyone else.
    var displayName: String {
        switch onEnum(of: self) {
        case .you: String(localized: "You")
        case .member(let member): member.name
        }
    }

    var isMe: Bool {
        if case .you = onEnum(of: self) { true } else { false }
    }
}

extension NameError {
    func message(maxLength: Int32) -> String {
        switch self {
        case .required: String(localized: "Enter a name")
        case .tooLong: String(localized: "Use at most \(Int(maxLength)) characters")
        case .duplicate: String(localized: "Someone in the group already has this name")
        }
    }
}
