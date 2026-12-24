import PlazaDesignSystem
import SwiftUI

/// The frame of the sign-in forms: what the step is for, then the fields and the buttons.
struct AuthForm<Content: View>: View {
    let title: Text
    let subtitle: Text
    @ViewBuilder let content: Content

    var body: some View {
        Form {
            Section {
                subtitle
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .plazaButtonRow()
            }
            content
        }
        .plazaListStyle()
        // Every field is a section, so that its error stands under it. The usual distance would push the button off the screen.
        .listSectionSpacing(.compact)
        // Closes the keyboard with a swipe down: a number pad has no key for it.
        .scrollDismissesKeyboard(.interactively)
        .plazaScreen(title: title)
    }
}

struct EmailField: View {
    @Binding var email: String

    var body: some View {
        TextField("Email", text: $email)
            .keyboardType(.emailAddress)
            // `.username`, not `.emailAddress`: it pairs the field with the password for Passwords.
            .textContentType(.username)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
    }
}
