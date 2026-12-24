import PlazaDesignSystem
import SwiftUI

extension View {
    /// Shows `text` at the bottom for a moment, then sets it back to `nil`. Only for what the screen itself doesn't show:
    /// iOS has no snackbar, so people don't expect one.
    func plazaToast(_ text: Binding<String?>) -> some View {
        modifier(ToastModifier(text: text))
    }
}

private struct ToastModifier: ViewModifier {
    @Binding var text: String?

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .bottom) {
                if let text {
                    ToastView(text: text)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.easeInOut(duration: PlazaMotion.base), value: text)
            // Another text restarts the clock.
            .task(id: text) {
                guard let text else { return }
                AccessibilityNotification.Announcement(text).post()
                guard (try? await Task.sleep(for: .seconds(3))) != nil else { return }
                self.text = nil
            }
    }
}
