import PlazaDesignSystem
import Shared
import SwiftUI

typealias ForgotPasswordModel = KotlinScreenModel<
    ForgotPasswordUiState, any ForgotPasswordIntent, any ForgotPasswordEffect
>

/// The first step of a password reset (ADR-043) — the twin of Compose `ForgotPasswordRoute`.
struct ForgotPasswordView: View {
    let route: AuthRouteForgotPassword

    @State private var model: ForgotPasswordModel?

    var body: some View {
        ForgotPasswordScreen(state: model?.state ?? .initial(email: route.email), send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? ForgotPasswordModel { ViewModels.shared.forgotPassword(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension ForgotPasswordUiState {
    static func initial(email: String) -> ForgotPasswordUiState {
        ForgotPasswordUiState(email: email, emailError: nil, canSubmit: true)
    }
}

/// The text field keeps local text: see `ExpenseFormFields`.
struct ForgotPasswordScreen: View {
    let state: ForgotPasswordUiState
    let send: (any ForgotPasswordIntent) -> Void

    @State private var email: String
    @FocusState private var isFocused: Bool

    init(state: ForgotPasswordUiState, send: @escaping (any ForgotPasswordIntent) -> Void) {
        self.state = state
        self.send = send
        _email = State(initialValue: state.email)
    }

    var body: some View {
        AuthForm(
            title: Text("Forgot password"),
            subtitle: Text("Enter the email of your account. We’ll send you a code to set a new password.")
        ) {
            Section {
                EmailField(email: $email.onSet { send(ForgotPasswordIntentEmailChanged(email: $0)) })
                    .focused($isFocused)
                    .submitLabel(.go)
                    .onSubmit(submit)
            } footer: {
                if let error = state.emailError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                Button("Continue", action: submit)
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSubmit)
                    .plazaButtonRow()
            }
        }
    }

    private func submit() {
        isFocused = false
        send(ForgotPasswordIntentSubmitClicked.shared)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ForgotPasswordScreen(
            state: ForgotPasswordUiState(email: "demo@plaza.dev", emailError: nil, canSubmit: true),
            send: { _ in }
        )
    }
}
