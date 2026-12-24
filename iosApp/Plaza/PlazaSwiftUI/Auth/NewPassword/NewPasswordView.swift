import PlazaDesignSystem
import Shared
import SwiftUI

typealias NewPasswordModel = KotlinScreenModel<NewPasswordUiState, any NewPasswordIntent, any NewPasswordEffect>

/// The last step of a password reset (ADR-043) — the twin of Compose `NewPasswordRoute`. Saving also signs in.
struct NewPasswordView: View {
    let route: AuthRouteNewPassword

    @State private var model: NewPasswordModel?

    var body: some View {
        NewPasswordScreen(state: model?.state ?? .initial(email: route.email), send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? NewPasswordModel { ViewModels.shared.choosePassword(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension NewPasswordUiState {
    static func initial(email: String) -> NewPasswordUiState {
        NewPasswordUiState(
            email: email, passwordError: nil, isExpired: false, canSubmit: true, canSavePassword: false
        )
    }
}

/// The text field keeps local text: see `ExpenseFormFields`.
struct NewPasswordScreen: View {
    let state: NewPasswordUiState
    let send: (any NewPasswordIntent) -> Void

    @State private var password = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        if state.isExpired {
            AuthForm(
                title: Text("New password"),
                subtitle: Text("This took too long, or the password was already changed. Ask for a new code.")
            ) {
                Section {
                    Button("Start again") { send(NewPasswordIntentBackClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                        .plazaButtonRow()
                }
            }
        } else {
            form
        }
    }

    private var form: some View {
        AuthForm(
            title: Text("New password"),
            subtitle: Text("This signs you in here and signs you out on all your other devices.")
        ) {
            Section {
                // Read only, but a field: Passwords takes from it whose password to replace.
                EmailField(email: .constant(state.email))
                    .foregroundStyle(Color.plazaTextSecondary)
                    .disabled(true)
                PasswordField(
                    title: "New password",
                    text: $password.onSet { send(NewPasswordIntentPasswordChanged(password: $0)) },
                    contentType: .newPassword
                )
                    .focused($isFocused)
                    .submitLabel(.go)
                    .onSubmit(submit)
            } footer: {
                if let error = state.passwordError {
                    FieldErrorText(
                        error.message(minLength: state.minPasswordLength, maxLength: state.maxPasswordLength)
                    )
                }
            }
            .plazaRowBackground()
            Section {
                Button("Save and log in", action: submit)
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSubmit)
                    .plazaButtonRow()
            }
        }
    }

    private func submit() {
        isFocused = false
        send(NewPasswordIntentSubmitClicked.shared)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        NewPasswordScreen(
            state: NewPasswordUiState(
                email: "demo@plaza.dev", passwordError: .tooShort, isExpired: false, canSubmit: true, canSavePassword: false
            ),
            send: { _ in }
        )
    }
}
