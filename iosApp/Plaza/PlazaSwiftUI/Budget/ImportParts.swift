import PlazaDesignSystem
import SwiftUI

/// A row to choose with a tap. What is already in the budget stays checked and can't be changed.
struct ImportRow: View {
    let title: String
    let subtitle: String?
    let amount: String
    let isSelected: Bool
    let isImported: Bool
    /// Why it isn't chosen by itself, instead of the subtitle.
    var note: Text?
    var category: ColorDot?
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack(spacing: PlazaSpacing.sm) {
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(isSelected ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                    .opacity(isImported ? 0.4 : 1)
                    .accessibilityHidden(true)
                category
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    Text(verbatim: title)
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextPrimary)
                    Group {
                        if isImported {
                            Text("Already in the budget")
                        } else if let note {
                            note
                        } else if let subtitle {
                            Text(verbatim: subtitle)
                        }
                    }
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
                }
                Spacer(minLength: PlazaSpacing.xs)
                AmountText(amount, direction: .neutral, accessibilityLabel: amount)
            }
            .contentShape(Rectangle())
        }
        .disabled(isImported)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

/// "Move 3 expenses", fixed at the bottom while something is chosen.
struct ImportButton: View {
    let count: Int32
    let action: () -> Void

    var body: some View {
        Button("Move \(Int(count)) expenses", action: action)
            .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.xs)
            .background(Color.plazaBgCanvas)
    }
}

/// Said once after the import: the chosen rows turn gray, but the budget itself isn't on the screen.
func importedText(count: Int32) -> String {
    String(localized: "\(Int(count)) expenses moved to the budget")
}
