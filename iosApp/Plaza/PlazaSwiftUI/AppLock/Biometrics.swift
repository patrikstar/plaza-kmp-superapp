import LocalAuthentication

/// Face ID or Touch ID, whichever the device has. Without a recognized person nothing happens: the PIN pad is behind the prompt.
enum Biometrics {
    case faceID, touchID

    /// `nil` when the person hasn't set it up, or doesn't let Plaza use it.
    static var available: Biometrics? {
        let context = LAContext()
        guard context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: nil) else { return nil }
        return switch context.biometryType {
        case .faceID: .faceID
        case .touchID: .touchID
        default: nil
        }
    }

    /// Apple's own names, the same in every language.
    var name: String {
        switch self {
        case .faceID: "Face ID"
        case .touchID: "Touch ID"
        }
    }

    var systemImage: String {
        switch self {
        case .faceID: "faceid"
        case .touchID: "touchid"
        }
    }

    /// Opens the system's prompt. The first time iOS asks whether Plaza may use Face ID.
    static func ask() async -> Bool {
        // A new one each time: a context remembers that it has already recognized the person.
        let context = LAContext()
        context.localizedFallbackTitle = String(localized: "Use PIN")
        return await (try? context.evaluatePolicy(
            .deviceOwnerAuthenticationWithBiometrics, localizedReason: String(localized: "Open Plaza")
        )) ?? false
    }
}
