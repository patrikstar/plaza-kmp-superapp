import SwiftUI
import SharedCompose

/// Bridges UIKit into SwiftUI: Compose Multiplatform renders into a single `UIViewController`,
/// and `UIViewControllerRepresentable` is SwiftUI's adapter for hosting one
/// (the mirror image of `AndroidView` / `ComposeView` interop on Android).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        // Top-level Kotlin function `MainViewController()` in MainViewController.kt
        // is exported to Swift as a static method of the `MainViewControllerKt` class.
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
        // Nothing to push from SwiftUI: Compose owns its own state.
    }
}

struct ContentView: View {
    var body: some View {
        // Compose draws edge-to-edge and handles insets itself (safeDrawingPadding in CatalogScreen),
        // so SwiftUI must not add safe-area padding around it.
        ComposeView()
            .ignoresSafeArea()
    }
}
