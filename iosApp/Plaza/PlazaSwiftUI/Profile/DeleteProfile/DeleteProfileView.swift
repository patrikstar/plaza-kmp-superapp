import PlazaDesignSystem
import Shared
import SwiftUI

typealias DeleteProfileModel = KotlinScreenModel<DeleteProfileUiState, any DeleteProfileIntent, any DeleteProfileEffect>

/// Typing the password is the confirmation (ADR-034) — the twin of Compose `DeleteProfileRoute`.
struct DeleteProfileView: View {
    @State private var model: DeleteProfileModel?

    var body: some View {
        DeleteProfileScreen(
            state: model?.state ?? DeleteProfileUiState(passwordError: nil, canSubmit: true),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .alert(
            Text("A purchase or a sale isn’t over"),
            isPresented: (model?.overlays ?? .empty)
                .presents(DeleteProfileDialogMoneyHeld.self, onDismiss: { model?.dismiss($0) })
        ) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Its money is held. Finish it in the marketplace, or cancel it, and then delete the profile.")
        }
        .alert(
            Text("A loan isn’t paid back"),
            isPresented: (model?.overlays ?? .empty)
                .presents(DeleteProfileDialogLoanOpen.self, onDismiss: { model?.dismiss($0) })
        ) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Pay it back first, and then delete the profile.")
        }
        .task {
            let model = model ?? DeleteProfileModel { ViewModels.shared.deleteProfile(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct DeleteProfileScreen: View {
    let state: DeleteProfileUiState
    let send: (any DeleteProfileIntent) -> Void

    @State private var password = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        AuthForm(
            title: Text(verbatim: String(localized: "profile.delete.title", defaultValue: "Delete profile")),
            subtitle: Text("Your profile and everything Plaza keeps on this phone will be deleted. This can’t be undone. Enter your password to confirm.")
        ) {
            Section {
                // Return only closes the keyboard: deleting takes a tap on the button.
                PasswordField(
                    title: "Password",
                    text: $password.onSet { send(DeleteProfileIntentPasswordChanged(password: $0)) },
                    contentType: .password
                )
                    .focused($isFocused)
            } footer: {
                if let error = state.passwordError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                Button("Delete profile for good", role: .destructive) {
                    isFocused = false
                    send(DeleteProfileIntentSubmitClicked.shared)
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
        DeleteProfileScreen(state: DeleteProfileUiState(passwordError: .wrong, canSubmit: true), send: { _ in })
    }
}
