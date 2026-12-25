import PlazaDesignSystem
import Shared
import SwiftUI

/// The one-time code of a large payment (ADR-030), for the screen or the sheet that sends it — twin of Compose
/// `PaymentCodeForm`.
struct PaymentCodeForm: View {
    /// Kotlin's code: it empties the field after a failed try.
    let code: String
    let length: Int
    let error: PaymentCodeError?
    /// Why the payment didn't go through, when the code isn't the reason.
    var problem: String?
    let isSending: Bool
    let onCodeChange: (String) -> Void
    let onNewCode: () -> Void

    @State private var typedCode = ""

    var body: some View {
        Form {
            Section {
                CodeField(
                    title: "One-time code",
                    code: $typedCode.onSet(onCodeChange),
                    length: length,
                    isWrong: error != nil
                )
                .disabled(isSending || error == .expired)
                .plazaButtonRow()
            } header: {
                Text("We’ve emailed you a code.").textCase(nil)
            } footer: {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    if let error { FieldErrorText(error.message) }
                    if let problem { FieldErrorText(problem) }
                }
            }
            Section {
                Button("Send a new code", action: onNewCode)
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                    .disabled(isSending)
                    .plazaButtonRow()
            }
        }
        .plazaListStyle()
        // Sends by itself once all the digits are in. An emptied field is Kotlin's own doing: no need to report it, and
        // the error under the field has to stay.
        .onChange(of: code) { _, new in if new.isEmpty { typedCode = "" } }
        .onChange(of: error) { _, error in
            guard let error else { return }
            typedCode = ""
            AccessibilityNotification.Announcement(error.message).post()
        }
    }
}

private extension PaymentCodeError {
    var message: String {
        switch self {
        case .invalid: String(localized: "Wrong code")
        case .expired: String(localized: "This code no longer works. Get a new one.")
        }
    }
}
