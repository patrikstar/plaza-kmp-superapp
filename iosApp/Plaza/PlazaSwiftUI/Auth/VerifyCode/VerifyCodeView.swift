import PlazaDesignSystem
import Shared
import SwiftUI

typealias VerifyCodeModel = KotlinScreenModel<VerifyCodeUiState, any VerifyCodeIntent, any VerifyCodeEffect>

/// The code from the email (ADR-021) — the twin of Compose `VerifyCodeRoute`. Kotlin checks a full code by itself.
struct VerifyCodeView: View {
    let route: AuthRouteVerifyCode

    @State private var model: VerifyCodeModel?

    var body: some View {
        VerifyCodeScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? VerifyCodeModel { ViewModels.shared.verifyCode(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension VerifyCodeUiState {
    static let loading = VerifyCodeUiState(
        isLoading: true, email: "", codeLength: 0, code: "", codeError: nil, resendSecondsLeft: 0, canResend: false,
        canSubmit: false
    )
}

struct VerifyCodeScreen: View {
    let state: VerifyCodeUiState
    let send: (any VerifyCodeIntent) -> Void

    var body: some View {
        if state.isLoading {
            Color.plazaBgCanvas
                .ignoresSafeArea()
                .overlay { ProgressView("Loading the code step") }
                .navigationTitle("Enter code")
        } else {
            CodeForm(state: state, send: send)
        }
    }
}

private struct CodeForm: View {
    let state: VerifyCodeUiState
    let send: (any VerifyCodeIntent) -> Void

    @State private var code = ""

    var body: some View {
        AuthForm(
            title: Text("Enter code"),
            subtitle: Text("We sent a \(Int(state.codeLength))-digit code to \(state.email).")
        ) {
            Section {
                CodeField(
                    title: "One-time code",
                    code: $code.onSet { send(VerifyCodeIntentCodeChanged(code: $0)) },
                    length: Int(state.codeLength),
                    isWrong: state.codeError != nil
                )
                .disabled(state.isLocked)
                .plazaButtonRow()
            } footer: {
                if let error = state.codeError { FieldErrorText(error.message) }
            }
            Section {
                buttons.plazaButtonRow()
            }
        }
        // A new code was sent: the old one is gone. Otherwise Kotlin never changes the text.
        .onChange(of: state.code) { _, new in if new.isEmpty { code = "" } }
        .onChange(of: state.codeError) { _, error in
            if let error { AccessibilityNotification.Announcement(error.message).post() }
        }
    }

    private var buttons: some View {
        VStack(spacing: PlazaSpacing.sm) {
            if state.isLocked {
                Button("Back") { send(VerifyCodeIntentBackClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            } else {
                Button("Verify") { send(VerifyCodeIntentSubmitClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSubmit)
                Button { send(VerifyCodeIntentResendClicked.shared) } label: {
                    resendLabel.monospacedDigit()
                }
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                .disabled(!state.canResend)
            }
        }
    }

    private var resendLabel: Text {
        guard state.resendSecondsLeft > 0 else { return Text("Send a new code") }
        let left = Duration.seconds(Int(state.resendSecondsLeft)).formatted(.time(pattern: .minuteSecond))
        return Text("Send a new code in \(left)")
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        VerifyCodeScreen(
            state: VerifyCodeUiState(
                isLoading: false, email: "demo@plaza.dev", codeLength: 6, code: "", codeError: .invalid,
                resendSecondsLeft: 27, canResend: false, canSubmit: false
            ),
            send: { _ in }
        )
    }
}
