import Foundation
import Observation
import Shared
import SwiftUI

/// SwiftUI side of the shared Kotlin `Navigator` (ADR-008, ADR-016) — the counterpart of Compose `NavDisplay`.
///
/// Two-way sync:
/// - Kotlin → Swift: every `backStack` emission is mirrored into `root` + `path`, which `NavigationStack(path:)`
///   renders (a ViewModel called `navigator.navigate(…)` → a push animation here).
/// - Swift → Kotlin: the user's swipe-back or the system back button pops `NavigationStack` by itself, which writes a
///   shorter `path` through the binding → `didSet` reports the new stack with `navigator.sync(stack:)`.
///
/// Modal routes (ADR-018): when the top of the Kotlin stack is a `ModalRoute`, it is not pushed onto `path` but
/// presented as `sheet` (`.sheet(item:)` in `RootView`) over the screens below. Swiping the sheet down sets `sheet` to
/// `nil` through the binding → the stack without it is reported with `navigator.sync(stack:)`, like a swipe-back.
/// One modal on top is supported; a modal deeper in the stack (sheet over sheet, push inside a sheet) is not rendered
/// yet — the Kotlin model allows it, SwiftUI will need nested presenters for it.
///
/// Tabs (ADR-045): a tab is the entry right above the root in the same Kotlin stack, `[Home, Chats, Chat(…)]`. Here it
/// becomes `selectedTab`, and `path` is what the tab has opened. Signed out the stack starts on another screen, and
/// there are no tabs.
///
/// `isApplyingKotlinState` breaks the loop: a `path`/`sheet` we just copied FROM Kotlin is not reported back.
/// (It would be harmless anyway — Kotlin's StateFlow drops equal values — but it keeps the flow easy to follow.)
@MainActor
@Observable
final class AppRouter {
    /// Bottom of the stack: the screen `NavigationStack` shows as its root view.
    private(set) var root: RouteKey
    /// `nil` while signed out: then there is no bar.
    private(set) var selectedTab: RouteKey?
    /// Everything above the root or the selected tab, in order. Bound to `NavigationStack(path:)`.
    var path: [RouteKey] {
        didSet { reportToKotlin() }
    }
    /// The modal route on top of the stack, if any. Bound to `.sheet(item:)`.
    var sheet: RouteKey? {
        didSet { reportToKotlin() }
    }

    /// In the order of the bar.
    @ObservationIgnored let tabs: [any AppTab]
    @ObservationIgnored private let navigator: Navigator
    @ObservationIgnored private var isApplyingKotlinState = false

    init(navigator: Navigator = Shell.shared.navigator(), tabs: [any AppTab] = Shell.shared.tabs()) {
        self.navigator = navigator
        self.tabs = tabs
        let screens = Screens(navigator.backStack.value, tabs: tabs)
        root = screens.root
        selectedTab = screens.tab
        path = screens.path
        sheet = screens.sheet
    }

    /// Mirrors the Kotlin back stack for as long as the app runs. Start from the root view's `.task {}`.
    func observe() async {
        for await stack in navigator.backStack {
            apply(stack)
        }
    }

    /// The user tapped a tab. Applied at once, not with the next `for await` value: `TabView` reads its selection right
    /// after writing it and would jump back.
    func select(tab: RouteKey) {
        navigator.selectTab(route: tab.route)
        apply(navigator.backStack.value)
    }

    /// Each tab has a `NavigationStack` of its own, but only the selected one can have screens above it.
    func path(of tab: RouteKey) -> Binding<[RouteKey]> {
        Binding(
            get: { self.selectedTab == tab ? self.path : [] },
            set: { if self.selectedTab == tab { self.path = $0 } }
        )
    }

    private func apply(_ stack: [any Route]) {
        guard !stack.isEmpty else { return }
        let screens = Screens(stack, tabs: tabs)
        isApplyingKotlinState = true
        // Assign only on change: an identical value would still notify observers and re-render.
        if screens.root != root { root = screens.root }
        if screens.tab != selectedTab { selectedTab = screens.tab }
        if screens.path != path { path = screens.path }
        if screens.sheet != sheet { sheet = screens.sheet }
        isApplyingKotlinState = false
    }

    /// The user changed `path` or `sheet` (swipe-back, swipe-down): tell the shared Navigator.
    private func reportToKotlin() {
        guard !isApplyingKotlinState else { return }
        let tab = selectedTab.flatMap { $0 == root ? nil : $0 }
        let keys = [root] + [tab].compactMap(\.self) + path + [sheet].compactMap(\.self)
        navigator.sync(stack: keys.map(\.route))
    }
}

/// The Kotlin stack, taken apart the way SwiftUI shows it.
private struct Screens {
    let root: RouteKey
    let tab: RouteKey?
    let path: [RouteKey]
    let sheet: RouteKey?

    /// - Parameter stack: never empty.
    init(_ stack: [any Route], tabs: [any AppTab]) {
        let keys = stack.map { RouteKey($0) }
        let tabKeys = tabs.map { RouteKey($0.route) }
        root = keys[0]
        var above = keys.dropFirst()
        if root != tabKeys.first {
            tab = nil
        } else if let next = above.first, tabKeys.contains(next) {
            tab = next
            above = above.dropFirst()
        } else {
            tab = root
        }
        if let top = above.last, top.route is any ModalRoute {
            sheet = top
            above = above.dropLast()
        } else {
            sheet = nil
        }
        path = Array(above)
    }
}

/// Makes a Kotlin `Route` usable as a `NavigationStack` path element, which must be `Hashable`.
///
/// Kotlin `Route` is exported as an Objective-C protocol, so `any Route` isn't `Hashable` itself. Every Kotlin object
/// is an `NSObject` underneath, and Kotlin `equals`/`hashCode` are exported as `isEqual(_:)`/`hash` — so data class
/// equality (`GroupDetails("lviv") == GroupDetails("lviv")`) works here exactly as in Kotlin.
struct RouteKey: Hashable, Identifiable {
    let route: any Route

    init(_ route: any Route) {
        self.route = route
    }

    /// For `.sheet(item:)`: a route is its own identity (data class equality).
    var id: RouteKey { self }

    static func == (lhs: RouteKey, rhs: RouteKey) -> Bool {
        (lhs.route as? NSObject)?.isEqual(rhs.route) ?? false
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine((route as? NSObject)?.hash ?? 0)
    }
}
