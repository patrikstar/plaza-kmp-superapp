import PlazaDesignSystem
import SwiftUI

/// A form row with what something is and its value — twin of Compose `PlazaValueRow`.
struct ValueRow: View {
    let title: Text
    let value: String
    /// The value can't be changed any more.
    var isLocked = false
    /// `nil`: the row only shows.
    var action: (() -> Void)?

    var body: some View {
        if let action {
            Button(action: action) { content }
        } else {
            content
        }
    }

    private var content: some View {
        LabeledContent {
            HStack(spacing: PlazaSpacing.xs) {
                Text(verbatim: value)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .multilineTextAlignment(.trailing)
                if isLocked {
                    Image(systemName: "lock.fill")
                        .font(.footnote)
                        .foregroundStyle(.tertiary)
                        .accessibilityLabel(Text("can’t be changed"))
                } else if action != nil {
                    DisclosureChevron()
                }
            }
        } label: {
            title.foregroundStyle(Color.plazaTextPrimary)
        }
        .accessibilityElement(children: .combine)
    }
}
