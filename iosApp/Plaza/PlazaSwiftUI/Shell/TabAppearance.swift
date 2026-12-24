import Foundation

/// How a tab of the bar looks (ADR-045), by the id of the Kotlin `AppTab` — twin of the Compose `TabAppearance`s.
struct TabAppearance {
    let title: String
    let systemImage: String

    init(id: String) {
        switch id {
        case "home":
            title = String(localized: "Home")
            systemImage = "house"
        case "chat":
            title = String(localized: "Chat")
            systemImage = "bubble.left.and.bubble.right"
        case "account":
            title = String(localized: "Account")
            systemImage = "person.crop.circle"
        case "settings":
            title = String(localized: "Settings")
            systemImage = "gearshape"
        default:
            // A new tab without its case here is a wiring bug, so it fails at once.
            preconditionFailure("No TabAppearance for \(id)")
        }
    }
}
