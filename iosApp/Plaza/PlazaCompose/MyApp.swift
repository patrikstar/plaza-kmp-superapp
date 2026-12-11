import SwiftUI
import SharedCompose

/// Entry point of the iOS-Compose app. `@main` marks the type that starts the app
/// (like the launcher Activity in AndroidManifest.xml).
@main
struct PlazaComposeApp: App {
    init() {
        // Like Application.onCreate on Android: start DI once, before any screen exists.
        // Kotlin `initKoin()` is exported as `doInitKoin()` (Objective-C reserves the `init` prefix).
        KoinInitKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
