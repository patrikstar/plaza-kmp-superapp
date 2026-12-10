import PlazaDesignSystem
import SwiftUI

@main
struct PlazaSwiftUIApp: App {
    init() {
        // Fonts live in the package's resource bundle, not in the app's Info.plist — register them at startup.
        PlazaFonts.register()
    }

    var body: some Scene {
        WindowGroup {
            CatalogView()
        }
    }
}
