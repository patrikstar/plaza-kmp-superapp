import PlazaDesignSystem
import SwiftUI

/// One of several; the chosen one has a check mark, as in the system's own lists.
struct ChoiceRow: View {
    let title: Text
    var subtitle: Text?
    let isSelected: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: PlazaSpacing.sm) {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    title
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaTextPrimary)
                    subtitle?
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "checkmark")
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.plazaBrandPrimary)
                    // Always takes its place, so the text does not move.
                    .opacity(isSelected ? 1 : 0)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
