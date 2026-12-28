import PlazaDesignSystem
import Shared
import SwiftUI

typealias ChangePasswordModel = KotlinScreenModel<
    ChangePasswordUiState, any ChangePasswordIntent, any ChangePasswordEffect
>

/// A new password for somebody who is signed in (ADR-043 Amendment 1) — the twin of Compose `ChangePasswordRoute`.
struct ChangePasswordView: View {
    @State private var model: ChangePasswordModel?

    var body: some View {
        ChangePasswordScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? ChangePasswordModel { ViewModels.shared.changePassword(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension ChangePasswordUiState {
    static var initial: ChangePasswordUiState {
        ChangePasswordUiState(email: "", currentError: nil, newError: nil, canSubmit: true, isChanged: false)
    }
}

/// The text fields keep local text: see `ExpenseFormFields`.
struct ChangePasswordScreen: View {
    let state: ChangePasswordUiState
    let send: (any ChangePasswordIntent) -> Void

    @State private var current = ""
    @State private var new = ""
    @FocusState private var focus: Field?

    private enum Field { case current, new }

    var body: some View {
        if state.isChanged {
            AuthForm(
                title: Text("Change password"),
                subtitle: Text("Your password is changed. Use the new one next time you log in.")
            ) {
                Section {
                    Button("Done") { send(ChangePasswordIntentBackClicked.shared) }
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
            title: Text("Change password"),
            subtitle: Text("You stay signed in here. All your other devices are signed out.")
        ) {
            Section {
                // Read only, but a field: Passwords takes from it whose password to replace.
                EmailField(email: .constant(state.email))
                    .foregroundStyle(Color.plazaTextSecondary)
                    .disabled(true)
                PasswordField(
                    title: "Current password",
                    text: $current.onSet { send(ChangePasswordIntentCurrentChanged(password: $0)) },
                    contentType: .password
                )
                .focused($focus, equals: .current)
                .submitLabel(.next)
                .onSubmit { focus = .new }
            } footer: {
                if let error = state.currentError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                PasswordField(
                    title: "New password",
                    text: $new.onSet { send(ChangePasswordIntentNewChanged(password: $0)) },
                    contentType: .newPassword
                )
                .focused($focus, equals: .new)
                .submitLabel(.go)
                .onSubmit(submit)
            } footer: {
                if let error = state.newError {
                    FieldErrorText(
                        error.message(minLength: state.minPasswordLength, maxLength: state.maxPasswordLength)
                    )
                }
            }
            .plazaRowBackground()
            Section {
                Button("Change password", action: submit)
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSubmit)
                    .plazaButtonRow()
            }
        }
    }

    private func submit() {
        focus = nil
        send(ChangePasswordIntentSubmitClicked.shared)
    }
}

private extension CurrentPasswordError {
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
        ChangePasswordScreen(
            state: ChangePasswordUiState(
                email: "demo@plaza.dev", currentError: .wrong, newError: .tooShort, canSubmit: true, isChanged: false
            ),
            send: { _ in }
        )
    }
}
