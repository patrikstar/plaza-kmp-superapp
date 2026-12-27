import PlazaDesignSystem
import SwiftUI

/// A part of a list didn't load, such as its next page: `text` says which, inside the list. Twin of Compose
/// `LoadErrorMessage`.
struct LoadErrorView: View {
    let text: Text
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: PlazaSpacing.xs) {
            text
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
            Button("Try again", action: onRetry)
        }
        .frame(maxWidth: .infinity)
    }
}
