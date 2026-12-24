import PlazaDesignSystem
import SwiftUI

/// A screen that offers something: what it is and what it means, then "yes" and "later" at the bottom.
struct LockExplanation: View {
    let title: Text
    let paragraphs: [Text]
    let accept: Text
    let decline: Text
    let onAccept: () -> Void
    let onDecline: () -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: PlazaSpacing.md) {
                PlazaMark().padding(.bottom, PlazaSpacing.md)
                title
                    .plazaTextStyle(.headline)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .accessibilityAddTraits(.isHeader)
                ForEach(paragraphs.indices, id: \.self) { index in
                    paragraphs[index]
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            }
            .multilineTextAlignment(.center)
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.xl)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: PlazaSpacing.sm) {
                Button(action: onAccept) { accept }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                Button(action: onDecline) { decline }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
            }
            .padding(PlazaSpacing.md)
        }
        .background(Color.plazaBgCanvas.ignoresSafeArea())
    }
}
