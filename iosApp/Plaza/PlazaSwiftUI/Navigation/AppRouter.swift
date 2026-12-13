import Foundation
import Observation
import Shared

/// SwiftUI side of the shared Kotlin `Navigator` (ADR-008, ADR-016) — the counterpart of Compose `NavDisplay`.
///
/// Two-way sync:
/// - Kotlin → Swift: every `backStack` emission is mirrored into `root` + `path`, which `NavigationStack(path:)`
///   renders (a ViewModel called `navigator.navigate(…)` → a push animation here).
/// - Swift → Kotlin: the user's swipe-back or the system back button pops `NavigationStack` by itself, which writes a
///   shorter `path` through the binding → `didSet` reports the new stack with `navigator.sync(stack:)`.
///
/// `isApplyingKotlinState` breaks the loop: a `path` we just copied FROM Kotlin is not reported back.
/// (It would be harmless anyway — Kotlin's StateFlow drops equal values — but it keeps the flow easy to follow.)
@MainActor
@Observable
final class AppRouter {
    /// Bottom of the stack: the screen `NavigationStack` shows as its root view.
    private(set) var root: RouteKey
    /// Everything above the root, in order. Bound to `NavigationStack(path:)`.
    var path: [RouteKey] {
        didSet {
            guard !isApplyingKotlinState else { return }
            navigator.sync(stack: [root.route] + path.map(\.route))
        }
    }

    @ObservationIgnored private let navigator: Navigator
    @ObservationIgnored private var isApplyingKotlinState = false

    init(navigator: Navigator = Navigation.shared.navigator()) {
        self.navigator = navigator
        let stack = navigator.backStack.value
        // The Kotlin stack is never empty (Navigator guarantees it), so `first!` is safe.
        root = RouteKey(stack.first!)
        path = stack.dropFirst().map(RouteKey.init)
    }

    /// Mirrors the Kotlin back stack for as long as the app runs. Start from the root view's `.task {}`.
    func observe() async {
        for await stack in navigator.backStack {
            guard let first = stack.first else { continue }
            isApplyingKotlinState = true
            let newRoot = RouteKey(first)
            if newRoot != root { root = newRoot }
            let newPath = stack.dropFirst().map(RouteKey.init)
            // Assign only on change: an identical array would still notify observers and re-render.
            if newPath != path { path = newPath }
            isApplyingKotlinState = false
        }
    }
}

/// Makes a Kotlin `Route` usable as a `NavigationStack` path element, which must be `Hashable`.
///
/// Kotlin `Route` is exported as an Objective-C protocol, so `any Route` isn't `Hashable` itself. Every Kotlin object
/// is an `NSObject` underneath, and Kotlin `equals`/`hashCode` are exported as `isEqual(_:)`/`hash` — so data class
/// equality (`GroupDetails("lviv") == GroupDetails("lviv")`) works here exactly as in Kotlin.
struct RouteKey: Hashable {
    let route: any Route

    init(_ route: any Route) {
        self.route = route
    }

    static func == (lhs: RouteKey, rhs: RouteKey) -> Bool {
        (lhs.route as? NSObject)?.isEqual(rhs.route) ?? false
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine((route as? NSObject)?.hash ?? 0)
    }
}
