import PlazaDesignSystem
import Shared
import SwiftUI

/// A root screen's content failed to load (ADR-017 Amendment 2): the message in place of the content, with Retry.
/// Twin of Compose `ContentErrorMessage`; show it before the skeleton.
struct ContentErrorView: View {
    let error: ContentError
    let onRetry: () -> Void

    var body: some View {
        ContentUnavailableView {
            Label(
                error.isNoConnection ? "No internet connection" : "Something went wrong",
                systemImage: error.isNoConnection ? "wifi.slash" : "exclamationmark.triangle"
            )
        } description: {
            Text(error.isNoConnection ? "Check your connection and try again." : "Please try again.")
        } actions: {
            Button("Try again", action: onRetry)
                .buttonStyle(PlazaButtonStyle(.primary))
        }
    }
}
