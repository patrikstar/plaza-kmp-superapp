import PlazaDesignSystem
import Shared
import SwiftUI

/// The root of the app, twin of Compose `PlazaApp`: the splash, then the screens. The first screen depends on the stored
/// session (ADR-028), so nothing of it exists before Kotlin's `AppStart` has decided.
struct RootView: View {
    @State private var hasStarted = false
    /// `nil` until the settings are read.
    @State private var theme: ThemeMode?
    @State private var isSplashFinished = false
    @State private var lock: AppLockWindow?

    var body: some View {
        ZStack {
            if isSplashFinished {
                ScreensView()
                    .transition(.opacity)
            } else {
                AnimatedSplash(isReady: hasStarted && theme != nil) {
                    // First the lock, so that nothing under it is seen even for a frame.
                    lock = AppLockWindow()
                    withAnimation(.easeInOut(duration: PlazaMotion.base)) { isSplashFinished = true }
                }
            }
        }
        .reportsUserActivity()
        .task {
            // Throws only when the task is cancelled.
            guard (try? await Shell.shared.appStart().start()) != nil else { return }
            hasStarted = true
        }
        .task(id: isSplashFinished) { await lock?.observe() }
        .task {
            for await newTheme in Shell.shared.themes() {
                theme = newTheme
            }
        }
        .tint(.plazaBrandPrimary)
        .preferredColorScheme(theme?.colorScheme)
    }
}

private extension ThemeMode {
    /// `nil` follows the device.
    var colorScheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}

/// The screens of the shared back stack through `AppRouter`: one `NavigationStack` while signed out, the tabs after it.
/// A modal route on top of the stack is shown as a sheet over either (ADR-018).
private struct ScreensView: View {
    @State private var router = AppRouter()
    @State private var counts: [String: Int] = [:]

    var body: some View {
        ZStack {
            if let selectedTab = router.selectedTab {
                tabs(selected: selectedTab)
                    .transition(.opacity)
            } else {
                ScreenStack(root: router.root, path: $router.path)
                    .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: PlazaMotion.base), value: router.selectedTab == nil)
        // Swipe-down writes `nil` back → AppRouter reports the shorter stack to Kotlin.
        .sheet(item: $router.sheet) { key in
            RouteView(route: key.route)
        }
        // Lives as long as the root view (= the app): keeps Swift in sync with every Kotlin back stack change.
        .task { await router.observe() }
        // Kotlin has removed the files of the pictures (ADR-034).
        .onChange(of: router.selectedTab == nil) { _, isSignedOut in
            if isSignedOut { PictureCache.clear() }
        }
        // Here and not on each tab, whose `.task` runs only while it is open.
        .task {
            for await newCounts in Shell.shared.tabCounts() {
                counts = newCounts.mapValues(\.intValue)
            }
        }
    }

    private func tabs(selected: RouteKey) -> some View {
        TabView(selection: Binding(get: { selected }, set: { router.select(tab: $0) })) {
            ForEach(router.tabs, id: \.id) { tab in
                let key = RouteKey(tab.route)
                let appearance = TabAppearance(id: tab.id)
                ScreenStack(root: key, path: router.path(of: key))
                    .tabItem { Label(appearance.title, systemImage: appearance.systemImage) }
                    .badge(counts[tab.id] ?? 0)
                    .tag(key)
            }
        }
    }
}

private struct ScreenStack: View {
    let root: RouteKey
    @Binding var path: [RouteKey]

    var body: some View {
        NavigationStack(path: $path) {
            RouteView(route: root.route)
                .navigationDestination(for: RouteKey.self) { key in
                    RouteView(route: key.route)
                        // What a tab opens covers the bar (ADR-045).
                        .toolbar(.hidden, for: .tabBar)
                }
        }
    }
}

/// `Route → View` for every feature. Each feature maps its own sealed route type (ADR-008).
private struct RouteView: View {
    let route: any Route

    var body: some View {
        if let appLock = route as? any AppLockRoute {
            AppLockDestination(route: appLock)
        } else if let auth = route as? any AuthRoute {
            AuthDestination(route: auth)
        } else if route is any SettingsRoute {
            SettingsView()
        } else if let accounts = route as? any AccountsRoute {
            AccountsDestination(route: accounts)
        } else if let banking = route as? any BankingRoute {
            BankingDestination(route: banking)
        } else if let budget = route as? any BudgetRoute {
            BudgetDestination(route: budget)
        } else if let chat = route as? any ChatRoute {
            ChatDestination(route: chat)
        } else if let kyc = route as? any KycRoute {
            KycDestination(route: kyc)
        } else if let loans = route as? any LoansRoute {
            LoansDestination(route: loans)
        } else if let marketplace = route as? any MarketplaceRoute {
            MarketplaceDestination(route: marketplace)
        } else if let profile = route as? any ProfileRoute {
            ProfileDestination(route: profile)
        } else if let rates = route as? any RatesRoute {
            RatesDestination(route: rates)
        } else if let split = route as? any SplitRoute {
            SplitDestination(route: split)
        } else if let subscriptions = route as? any SubscriptionsRoute {
            SubscriptionsDestination(route: subscriptions)
        } else if let tickets = route as? any TicketsRoute {
            TicketsDestination(route: tickets)
        } else if let transfers = route as? any TransfersRoute {
            TransfersDestination(route: transfers)
        } else {
            let _ = assertionFailure("No screen for \(route)")
        }
    }
}
