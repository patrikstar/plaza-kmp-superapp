import PlazaDesignSystem
import Shared
import SwiftUI

/// In place of a screen that only the Compose clients have so far (ROADMAP, SwiftUI catch-up). Goes away with the last one.
struct NotInThisVersionView: View {
    var body: some View {
        ContentUnavailableView {
            Label("Not here yet", systemImage: "hammer")
        } description: {
            Text("This screen isn’t in this version of the app yet.")
        } actions: {
            Button("Continue") { _ = Shell.shared.navigator().back() }
                .buttonStyle(PlazaButtonStyle(.primary))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.plazaBgCanvas.ignoresSafeArea())
    }
}
