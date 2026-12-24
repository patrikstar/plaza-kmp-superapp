import PlazaDesignSystem
import Shared
import SwiftUI

typealias SignInModel = KotlinScreenModel<SignInUiState, any SignInIntent, any SignInEffect>

/// Email and password, the first step of sign-in (ADR-021) — the twin of Compose `SignInRoute`. Back is NavigationStack's
/// own button; AppRouter reports it to Kotlin.
struct SignInView: View {
    @State private var model: SignInModel?

    var body: some View {
        SignInScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? SignInModel { ViewModels.shared.signIn(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SignInUiState {
    static let initial = SignInUiState(
        email: "", emailError: nil, passwordError: nil, isCredentialsRejected: false, canSubmit: true,
        canSavePassword: false
    )
}

/// Text fields keep local text: see `ExpenseFormFields`.
struct SignInScreen: View {
    let state: SignInUiState
    let send: (any SignInIntent) -> Void

    @State private var email = ""
    @State private var password = ""
    @FocusState private var focusedField: Field?

    private enum Field { case email, password }

    var body: some View {
        AuthForm(title: title, subtitle: Text("Enter the email and password of your account.")) {
            Section {
                EmailField(email: $email.onSet { send(SignInIntentEmailChanged(email: $0)) })
                    .focused($focusedField, equals: .email)
                    .submitLabel(.next)
                    .onSubmit { focusedField = .password }
            } footer: {
                if let error = state.emailError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                PasswordField(
                    title: "Password",
                    text: $password.onSet { send(SignInIntentPasswordChanged(password: $0)) },
                    contentType: .password
                )
                    .focused($focusedField, equals: .password)
                    .submitLabel(.go)
                    .onSubmit(submit)
            } footer: {
                VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                    if state.passwordError != nil {
                        FieldErrorText(String(localized: "Enter your password"))
                    } else if state.isCredentialsRejected {
                        FieldErrorText(rejected)
                    }
                    Button("Forgot password?") {
                        focusedField = nil
                        send(SignInIntentForgotPasswordClicked.shared)
                    }
                    .font(.footnote.weight(.semibold))
                }
            }
            .plazaRowBackground()
            Section {
                VStack(spacing: PlazaSpacing.sm) {
                    Button("Continue", action: submit)
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                        .disabled(!state.canSubmit)
                    Button("Create an account") { send(SignInIntentSignUpClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                }
                .plazaButtonRow()
            }
        }
        .onChange(of: state.isCredentialsRejected) { _, isRejected in
            // The text appears away from VoiceOver's cursor.
            if isRejected { AccessibilityNotification.Announcement(rejected).post() }
        }
    }

    /// A key of its own: in Ukrainian the title and the button "Log in" are different words.
    private var title: Text { Text(verbatim: String(localized: "auth.signIn.title", defaultValue: "Log in")) }

    private var rejected: String { String(localized: "Wrong email or password") }

    private func submit() {
        focusedField = nil
        send(SignInIntentSubmitClicked.shared)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        SignInScreen(
            state: SignInUiState(
                email: "", emailError: .invalidFormat, passwordError: nil, isCredentialsRejected: true, canSubmit: true,
                canSavePassword: false
            ),
            send: { _ in }
        )
    }
}
