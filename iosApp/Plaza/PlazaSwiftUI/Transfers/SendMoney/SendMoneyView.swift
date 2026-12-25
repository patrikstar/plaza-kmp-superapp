import PlazaDesignSystem
import Shared
import SwiftUI

typealias SendMoneyModel = KotlinScreenModel<SendMoneyUiState, any SendMoneyIntent, any SendMoneyEffect>

/// Money to another person (ADR-030) — the twin of Compose `SendMoneyRoute`. The form, the review and the code are steps
/// of one screen in Kotlin, not three routes.
struct SendMoneyView: View {
    let route: TransfersRouteSendMoney
    @State private var model: SendMoneyModel?

    var body: some View {
        SendMoneyScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? SendMoneyModel { ViewModels.shared.sendMoney(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SendMoneyUiState {
    static let loading = SendMoneyUiState(
        isLoading: true, step: .form, recipients: [], people: [], selectedRecipientId: nil, name: "", nameError: false,
        account: "", accountError: nil, saveRecipient: true, accounts: [], fromId: nil, amount: "", amountError: nil,
        currencyCode: "", purpose: nil, isAmountFixed: false, fixedAmount: nil, formError: nil, review: nil, code: "",
        codeLength: 0, codeError: nil, isSending: false
    )
}

struct SendMoneyScreen: View {
    let state: SendMoneyUiState
    let send: (any SendMoneyIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: title, isCompact: true)
            // The system's button and swipe leave the screen: right for the form, but a later step goes one step back.
            .navigationBarBackButtonHidden(state.step != .form)
            .toolbar {
                if state.step != .form {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Back", systemImage: "chevron.backward") { send(SendMoneyIntentBackClicked.shared) }
                            // As the system's own back button.
                            .tint(.primary)
                    }
                }
            }
            .animation(.easeInOut(duration: PlazaMotion.fast), value: state.step)
    }

    private var title: Text {
        switch state.step {
        case .form: Text("Send money")
        case .review: Text("Check the payment")
        case .code: Text("Enter the code")
        }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your accounts")
        } else {
            switch state.step {
            case .form:
                SendMoneyForm(state: state, send: send)
            case .review:
                if let review = state.review {
                    PaymentReviewView(review: review, isSending: state.isSending) { send(SendMoneyIntentSendClicked.shared) }
                }
            case .code:
                PaymentCodeView(state: state, send: send)
            }
        }
    }
}

private struct PaymentReviewView: View {
    let review: PaymentReview
    let isSending: Bool
    let onSend: () -> Void

    var body: some View {
        List {
            Section {
                ValueRow(title: PaymentText.to, value: review.recipientName)
                ValueRow(title: PaymentText.account, value: review.recipientAccount)
                ValueRow(title: PaymentText.from, value: review.fromAccountName)
                ValueRow(title: Text("Amount"), value: review.amount)
                if let purpose = review.purpose { ValueRow(title: PaymentText.purpose, value: purpose) }
            } footer: {
                if review.needsCode { Text("An amount this large needs a one-time code.") }
            }
            .plazaRowBackground()
            Section {
                Button(action: onSend) { review.needsCode ? Text("Get a code") : Text("Send") }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(isSending)
                    .plazaButtonRow()
            }
        }
        .plazaListStyle()
    }
}

private struct PaymentCodeView: View {
    let state: SendMoneyUiState
    let send: (any SendMoneyIntent) -> Void

    @State private var code = ""

    var body: some View {
        Form {
            Section {
                CodeField(
                    title: "One-time code",
                    code: $code.onSet { send(SendMoneyIntentCodeChanged(code: $0)) },
                    length: Int(state.codeLength),
                    isWrong: state.codeError != nil
                )
                .disabled(state.isSending || state.codeError == .expired)
                .plazaButtonRow()
            } header: {
                Text("We’ve emailed you a code.").textCase(nil)
            } footer: {
                if let error = state.codeError { FieldErrorText(error.message) }
            }
            Section {
                Button("Send a new code") { send(SendMoneyIntentNewCodeClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                    .disabled(state.isSending)
                    .plazaButtonRow()
            }
        }
        .plazaListStyle()
        // Sends by itself once all the digits are in. An emptied field is Kotlin's own doing: no need to report it, and
        // the error under the field has to stay.
        .onChange(of: state.code) { _, new in if new.isEmpty { code = "" } }
        .onChange(of: state.codeError) { _, error in
            guard let error else { return }
            code = ""
            AccessibilityNotification.Announcement(error.message).post()
        }
    }
}

/// The same words on the review and on the payment's own screen.
enum PaymentText {
    static var to: Text { Text(String(localized: "payment.to", defaultValue: "To")) }
    static var account: Text { Text(String(localized: "payment.account", defaultValue: "Account")) }
    static var from: Text { Text(String(localized: "payment.from", defaultValue: "From")) }
    static var purpose: Text { Text(String(localized: "payment.purpose", defaultValue: "For")) }
}

private extension PaymentCodeError {
    var message: String {
        switch self {
        case .invalid: String(localized: "Wrong code")
        case .expired: String(localized: "This code no longer works. Get a new one.")
        }
    }
}

#Preview("Review") {
    let _ = PlazaFonts.register()
    NavigationStack {
        PaymentReviewView(
            review: PaymentReview(
                recipientName: "Olena Kovalenko", recipientAccount: "UA32 … 9876", fromAccountName: "Regular account",
                amount: "₴ 1 200,00", purpose: "Split · Weekend in Lviv", needsCode: true
            ),
            isSending: false, onSend: {}
        )
    }
}

#Preview("Form") {
    let _ = PlazaFonts.register()
    NavigationStack {
        SendMoneyScreen(
            state: SendMoneyUiState(
                isLoading: false, step: .form,
                recipients: [RecipientOption(id: "r1", name: "Olena Kovalenko", account: "UA32 … 9876", isCard: false)],
                people: [PersonOption(name: "Iryna", groupName: "Weekend in Lviv")], selectedRecipientId: nil,
                name: "Iryna", nameError: false, account: "UA21 3220", accountError: .invalid, saveRecipient: true,
                accounts: [AccountOption(id: "a", name: "Regular account", balance: "₴ 48 210,50", currencyCode: "UAH")],
                fromId: "a", amount: "1200", amountError: nil, currencyCode: "UAH", purpose: nil, isAmountFixed: false,
                fixedAmount: nil, formError: nil, review: nil, code: "", codeLength: 0, codeError: nil, isSending: false
            ),
            send: { _ in }
        )
    }
}
