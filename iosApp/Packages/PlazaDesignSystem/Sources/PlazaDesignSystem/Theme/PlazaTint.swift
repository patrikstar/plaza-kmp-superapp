import SwiftUI

/// A soft fill that tells one thing from another: a mini-app, an account, a group. Never the only signal (ADR-010).
/// SwiftUI twin of Compose `PlazaTint`.
public enum PlazaTint: CaseIterable, Sendable {
    case coral, mint, amber, indigo, pink

    public var container: Color {
        switch self {
        case .coral: .plazaTintCoral
        case .mint: .plazaTintMint
        case .amber: .plazaTintAmber
        case .indigo: .plazaTintIndigo
        case .pink: .plazaTintPink
        }
    }

    /// Icons and letters on `container`.
    public var content: Color {
        switch self {
        case .coral: .plazaOnTintCoral
        case .mint: .plazaOnTintMint
        case .amber: .plazaOnTintAmber
        case .indigo: .plazaOnTintIndigo
        case .pink: .plazaOnTintPink
        }
    }

    /// The same name always gets the same tint, also on Android: this is Kotlin's `String.hashCode()`.
    /// Swift's own `hashValue` is seeded anew on every launch, so the colors would change each time.
    public static func of(_ name: String) -> PlazaTint {
        let hash = name.utf16.reduce(Int32(0)) { $0 &* 31 &+ Int32($1) }
        let count = allCases.count
        return allCases[((Int(hash) % count) + count) % count]
    }
}
