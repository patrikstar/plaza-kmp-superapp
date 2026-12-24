import PlazaDesignSystem
import SwiftUI

/// A password with a "Show" button. `contentType` tells iOS what to offer: `.password` fills in a saved one, `.newPassword`
/// suggests a strong one. iOS offers to save it by itself when the screen with the field goes away.
struct PasswordField: View {
    let title: LocalizedStringKey
    @Binding var text: String
    let contentType: UITextContentType

    @State private var isVisible = false
    @FocusState private var focus: Half?

    private enum Half { case hidden, visible }

    var body: some View {
        HStack {
            // SwiftUI has no field that does both, so there are two with the same text. Both stay: when a password field goes away,
            // iOS takes the form for sent and asks whether to save the password.
            ZStack {
                SecureField(title, text: $text)
                    .opacity(isVisible ? 0 : 1)
                    .accessibilityHidden(isVisible)
                    .allowsHitTesting(!isVisible)
                    .focused($focus, equals: .hidden)
                TextField(title, text: $text)
                    .opacity(isVisible ? 1 : 0)
                    .accessibilityHidden(!isVisible)
                    .allowsHitTesting(isVisible)
                    .focused($focus, equals: .visible)
            }
            .textContentType(contentType)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            Button {
                isVisible.toggle()
                // The keyboard stays, in the other field.
                if focus != nil { focus = isVisible ? .visible : .hidden }
            } label: {
                Label(isVisible ? "Hide" : "Show", systemImage: isVisible ? "eye.slash" : "eye")
                    .labelStyle(.iconOnly)
            }
            // Without a style of its own, a button makes its whole `Form` row tappable.
            .buttonStyle(.borderless)
            .foregroundStyle(Color.plazaTextSecondary)
        }
    }
}
