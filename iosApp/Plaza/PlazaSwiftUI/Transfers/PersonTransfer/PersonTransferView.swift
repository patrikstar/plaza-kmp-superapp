import PlazaDesignSystem
import Shared
import SwiftUI

typealias PersonTransferModel = KotlinScreenModel<
    PersonTransferUiState, any PersonTransferIntent, any PersonTransferEffect
>

/// The sheet that sends money to another user of Plaza, asks them for it, or pays what they asked for (ADR-047) — the twin
/// of Compose `PersonTransferRoute`.
struct PersonTransferView: View {
    let target: PersonTransfer
    @State private var model: PersonTransferModel?

    var body: some View {
        PersonTransferScreen(state: model?.state ?? .loading(target), send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? PersonTransferModel { ViewModels.shared.personTransfer(store: $0, target: target) }
                self.model = model
                await model.observe()
            }
    }
}

private extension PersonTransferUiState {
    static func loading(_ target: PersonTransfer) -> PersonTransferUiState {
        PersonTransferUiState(
            personName: target.personName, isLoading: true, askedAmount: nil, purchase: target.held?.title, accounts: [],
            accountId: nil, amount: "", amountError: nil, currencyCode: "", error: nil, isOffline: false, isCodeStep: false, code: "", codeLength: 0,
            codeError: nil, isSending: false
        )
    }
}

struct PersonTransferScreen: View {
    let state: PersonTransferUiState
    let send: (any PersonTransferIntent) -> Void

    var body: some View {
        SheetScreen(
            title: state.isCodeStep ? Text("Enter the code") : Text("Money: \(state.personName)"),
            onCancel: { send(PersonTransferIntentCloseClicked.shared) }
        ) {
            if state.isLoading {
                ProgressView("Loading your accounts").frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if state.isCodeStep {
                PaymentCodeForm(
                    code: state.code, length: Int(state.codeLength), error: state.codeError, problem: problem,
                    isSending: state.isSending,
                    onCodeChange: { send(PersonTransferIntentCodeChanged(code: $0)) },
                    onNewCode: { send(PersonTransferIntentNewCodeClicked.shared) }
                )
            } else {
                PersonTransferForm(state: state, problem: problem, send: send)
            }
        }
        .onChange(of: problem) { _, problem in
            if let problem { AccessibilityNotification.Announcement(problem).post() }
        }
    }

    /// Why nothing can be sent, or wasn't.
    private var problem: String? {
        if let error = state.error { return message(for: error) }
        return state.isOffline
            ? String(localized: "No connection. Check it and try again: nothing is sent twice.")
            : nil
    }

    private func message(for error: PersonTransferError) -> String {
        switch error {
        case .insufficientFunds: String(localized: "Not enough money on this account")
        case .noAccount: String(localized: "You need an account first. Open one on the main screen.")
        case .noAccountInCurrency: String(localized: "None of your accounts is in \(state.currencyCode)")
        case .personCurrency:
            String(localized: "\(state.personName) has no account in \(state.currencyCode). Choose another account.")
        case .requestClosed: String(localized: "This request is no longer open.")
        case .notForSale:
            String(localized: "It can’t be bought any more: somebody was faster, or the price has changed.")
        }
    }
}

private struct PersonTransferForm: View {
    let state: PersonTransferUiState
    let problem: String?
    let send: (any PersonTransferIntent) -> Void

    @State private var amount: String
    @FocusState private var isAmountFocused: Bool

    init(state: PersonTransferUiState, problem: String?, send: @escaping (any PersonTransferIntent) -> Void) {
        self.state = state
        self.problem = problem
        self.send = send
        // Back from the code step the form is made anew.
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        Form {
            Section {
                if let askedAmount = state.askedAmount {
                    VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                        (state.purchase.map { Text(verbatim: $0) } ?? Text("\(state.personName) asks you for"))
                            .plazaTextStyle(.caption)
                            .foregroundStyle(Color.plazaTextSecondary)
                        Text(verbatim: askedAmount)
                            .plazaTextStyle(.amountHero)
                            .foregroundStyle(Color.plazaTextPrimary)
                    }
                    .accessibilityElement(children: .combine)
                } else {
                    AmountField(
                        title: "Amount",
                        text: $amount.onSet { send(PersonTransferIntentAmountChanged(amount: $0)) },
                        currencyCode: state.currencyCode
                    )
                    .focused($isAmountFocused)
                }
            } footer: {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    if let error = state.amountError { FieldErrorText(error.message) }
                    if state.accounts.isEmpty, let problem { FieldErrorText(problem) }
                }
            }
            .plazaRowBackground()
            if !state.accounts.isEmpty {
                Section {
                    AccountPicker(
                        title: String(localized: "Your account"), accounts: state.accounts, selectedId: state.accountId
                    ) { send(PersonTransferIntentAccountSelected(accountId: $0)) }
                    .labelsHidden()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    // The menu has a margin of its own.
                    .padding(.leading, -PlazaSpacing.sm)
                } header: {
                    Text("Your account").textCase(nil)
                } footer: {
                    if let problem { FieldErrorText(problem) }
                }
                .plazaRowBackground()
            }
            Section {
                HStack(spacing: PlazaSpacing.sm) {
                    if state.askedAmount == nil {
                        Button("Ask for it") { send(PersonTransferIntentRequestClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                            .disabled(!state.canRequest)
                    }
                    Button { send(PersonTransferIntentSendClicked.shared) } label: {
                        state.askedAmount == nil ? Text("Send") : Text("Pay")
                    }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSend)
                }
                .plazaButtonRow()
            } footer: {
                if state.purchase == nil {
                    Text("No real money moves. It arrives at once.")
                } else {
                    Text(
                        "No real money moves. Plaza holds the money: \(state.personName) gets it when you say you have your purchase."
                    )
                }
            }
        }
        .onAppear { isAmountFocused = state.askedAmount == nil }
    }
}

private extension PersonTransferUiState {
    static func preview(askedAmount: String? = nil, isOffline: Bool = false) -> PersonTransferUiState {
        PersonTransferUiState(
            personName: "Marta", isLoading: false, askedAmount: askedAmount, purchase: nil,
            accounts: [
                AccountOption(id: "a", name: "Regular account", balance: "₴ 48 210,50", currencyCode: "UAH"),
                AccountOption(id: "b", name: "Currency account", balance: "€ 1 640,00", currencyCode: "EUR"),
            ],
            accountId: "a", amount: "350", amountError: nil, currencyCode: "UAH", error: nil, isOffline: isOffline,
            isCodeStep: false, code: "", codeLength: 0, codeError: nil, isSending: false
        )
    }
}

#Preview("Send or ask") {
    let _ = PlazaFonts.register()
    PersonTransferScreen(state: .preview(), send: { _ in })
}

#Preview("Pay a request") {
    let _ = PlazaFonts.register()
    PersonTransferScreen(state: .preview(askedAmount: "₴ 350,00", isOffline: true), send: { _ in })
}
