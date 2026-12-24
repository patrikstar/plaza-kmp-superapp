import PlazaDesignSystem
import Shared
import SwiftUI

typealias DeleteAccountModel = KotlinScreenModel<DeleteAccountUiState, any DeleteAccountIntent, any DeleteAccountEffect>

/// Typing the password is the confirmation (ADR-034) — the twin of Compose `DeleteAccountRoute`.
struct DeleteAccountView: View {
    @State private var model: DeleteAccountModel?

    var body: some View {
        DeleteAccountScreen(
            state: model?.state ?? DeleteAccountUiState(passwordError: nil, canSubmit: true),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? DeleteAccountModel { ViewModels.shared.deleteAccount(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct DeleteAccountScreen: View {
    let state: DeleteAccountUiState
    let send: (any DeleteAccountIntent) -> Void

    @State private var password = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        AuthForm(
            title: Text(verbatim: String(localized: "auth.deleteAccount.title", defaultValue: "Delete account")),
            subtitle: Text("Your account and everything Plaza keeps on this phone will be deleted. This can’t be undone. Enter your password to confirm.")
        ) {
            Section {
                // Return only closes the keyboard: deleting takes a tap on the button.
                PasswordField(
                    title: "Password",
                    text: $password.onSet { send(DeleteAccountIntentPasswordChanged(password: $0)) },
                    contentType: .password
                )
                    .focused($isFocused)
            } footer: {
                if let error = state.passwordError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                Button("Delete account for good", role: .destructive) {
                    isFocused = false
                    send(DeleteAccountIntentSubmitClicked.shared)
                }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .disabled(!state.canSubmit)
                .plazaButtonRow()
            }
        }
    }
}

private extension DeletePasswordError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter your password")
        case .wrong: String(localized: "Wrong password")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        DeleteAccountScreen(state: DeleteAccountUiState(passwordError: .wrong, canSubmit: true), send: { _ in })
    }
}
