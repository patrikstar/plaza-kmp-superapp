import PlazaDesignSystem
import SwiftUI

/// A row's second line, also saying that the server doesn't know yet (ADR-053).
func withSendingState(_ text: String, isUnsent: Bool) -> String {
    isUnsent ? "\(text) · \(String(localized: "Not sent yet"))" : text
}

/// Something I did wasn't taken by the server: a section of a `List`. Stays until it is read: it is about money.
struct LostChangesSection: View {
    let groupName: String
    let isGroupGone: Bool
    let onSeen: () -> Void

    var body: some View {
        Section {
            VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                Text("A change wasn’t saved")
                    .plazaTextStyle(.title)
                    .foregroundStyle(Color.plazaTextPrimary)
                explanation
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            .accessibilityElement(children: .combine)
            Button("OK", action: onSeen)
        }
        .plazaRowBackground()
    }

    private var explanation: Text {
        isGroupGone
            ? Text("You are no longer in “\(groupName)”, so your last changes were not saved.")
            : Text("Something you did in “\(groupName)” was not accepted. The group is shown as the others see it.")
    }
}
