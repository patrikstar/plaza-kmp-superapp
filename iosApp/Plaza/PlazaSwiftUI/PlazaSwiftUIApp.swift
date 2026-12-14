import PlazaDesignSystem
import Shared
import SwiftUI

@main
struct PlazaSwiftUIApp: App {
    init() {
        // Fonts live in the package's resource bundle, not in the app's Info.plist — register them at startup.
        PlazaFonts.register()
        // Like Application.onCreate on Android: start DI once, before any screen exists.
        KoinInitKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            // Navigation root: renders the shared Kotlin back stack (AppRouter).
            RootView()
        }
    }
}
