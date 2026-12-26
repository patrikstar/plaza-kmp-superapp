import PlazaDesignSystem
import SwiftUI

extension View {
    /// The main actions of a screen in a row at its bottom, over what scrolls — twin of the `actionBar` of Compose
    /// `PlazaScreenScaffold`.
    func plazaBottomActions(isVisible: Bool = true, @ViewBuilder actions: () -> some View) -> some View {
        safeAreaInset(edge: .bottom, spacing: 0) {
            if isVisible {
                HStack(spacing: PlazaSpacing.sm) { actions() }
                    .padding(.horizontal, PlazaSpacing.md)
                    .padding(.vertical, PlazaSpacing.xs)
                    .frame(maxWidth: .infinity)
                    .background(Color.plazaBgCanvas)
            }
        }
    }

    /// While leaving would lose something, Back goes to Kotlin, which asks about it first. The system's own button and swipe
    /// would just leave.
    func asksBeforeLeaving(_ hasChanges: Bool, onBack: @escaping () -> Void) -> some View {
        navigationBarBackButtonHidden(hasChanges)
            .toolbar {
                if hasChanges {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Back", systemImage: "chevron.backward", action: onBack)
                            // As the system's own back button.
                            .tint(.primary)
                    }
                }
            }
    }
}
