import PlazaDesignSystem
import Shared
import SwiftUI

/// The app's single `NavigationStack`, driven by the shared Navigator through `AppRouter`.
/// Twin of Compose `PlazaApp`. Tabs (one NavigationStack per tab inside a TabView) come with the shell.
struct RootView: View {
    @State private var router = AppRouter()

    var body: some View {
        NavigationStack(path: $router.path) {
            RouteView(route: router.root.route)
                .navigationDestination(for: RouteKey.self) { key in
                    RouteView(route: key.route)
                }
        }
        // Lives as long as the root view (= the app): keeps Swift in sync with every Kotlin back stack change.
        .task { await router.observe() }
    }
}

/// `Route → View` for every feature. Each feature maps its own sealed route type (ADR-008).
private struct RouteView: View {
    let route: any Route

    var body: some View {
        if let split = route as? any SplitRoute {
            SplitDestination(route: split)
        } else {
            // Only reachable if a feature adds routes without registering its views here.
            ContentUnavailableView("Unknown screen", systemImage: "questionmark.square.dashed")
        }
    }
}
