import SwiftUI

/// Transient message (the iOS stand-in for Material's Snackbar, which has no system equivalent on iOS).
/// Hidden from VoiceOver: the caller announces the text itself (`AccessibilityNotification.Announcement`).
public struct ToastView: View {
    private let text: String

    public init(text: String) {
        self.text = text
    }

    public var body: some View {
        Text(verbatim: text)
            .plazaTextStyle(.label)
            .foregroundStyle(Color.plazaTextPrimary)
            .multilineTextAlignment(.center)
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.sm)
            .background(.regularMaterial, in: Capsule())
            .padding(.horizontal, PlazaSpacing.lg)
            .padding(.bottom, PlazaSpacing.md)
            .accessibilityHidden(true)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    ZStack(alignment: .bottom) {
        Color.plazaBgCanvas.ignoresSafeArea()
        ToastView(text: "Expense added")
    }
}
