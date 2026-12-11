import PlazaDesignSystem
import SwiftUI

/// Transient message (the iOS stand-in for Material's Snackbar, which has no system equivalent on iOS).
/// Hidden from VoiceOver: the model announces the text itself (AccessibilityNotification.Announcement).
struct ToastView: View {
    let text: String

    var body: some View {
        Text(text)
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
