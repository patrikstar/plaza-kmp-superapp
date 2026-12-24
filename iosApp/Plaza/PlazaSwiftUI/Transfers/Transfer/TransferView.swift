import PlazaDesignSystem
import Shared
import SwiftUI

typealias TransferModel = KotlinScreenModel<TransferUiState, any TransferIntent, any TransferEffect>

/// The sheet for money between my own accounts (ADR-029) — the twin of Compose `TransferRoute`.
struct TransferView: View {
    let route: TransfersRouteBetweenAccounts
    @State private var model: TransferModel?

    var body: some View {
        TransferScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? TransferModel { ViewModels.shared.transfer(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension TransferUiState {
    static let loading = TransferUiState(
        isLoading: true, accounts: [], fromId: nil, toId: nil, amount: "", amountError: nil, currencyCode: "",
        isQuoting: false, receive: nil, rate: nil, isRateChanged: false, error: nil, canSend: false
    )
}

struct TransferScreen: View {
    let state: TransferUiState
    let send: (any TransferIntent) -> Void

    @State private var amount = ""
    @FocusState private var isAmountFocused: Bool

    var body: some View {
        SheetScreen(
            title: Text("Transfer"),
            confirm: Text("Send"),
            canConfirm: state.canSend,
            onCancel: { send(TransferIntentCloseClicked.shared) },
            onConfirm: { send(TransferIntentSendClicked.shared) }
        ) {
            if state.isLoading {
                ProgressView("Loading your accounts").frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                form
            }
        }
        .onChange(of: quote) { _, quote in
            if let quote { AccessibilityNotification.Announcement(quote.text).post() }
        }
    }

    private var form: some View {
        Form {
            Section {
                AccountPicker(
                    title: String(localized: "transfer.from", defaultValue: "From"),
                    accounts: state.accounts, selectedId: state.fromId
                ) { send(TransferIntentFromSelected(accountId: $0)) }
                AccountPicker(
                    title: String(localized: "transfer.to", defaultValue: "To"),
                    accounts: state.targets, selectedId: state.toId
                ) { send(TransferIntentToSelected(accountId: $0)) }
            }
            .plazaRowBackground()
            Section {
                AmountField(
                    title: "Amount",
                    text: $amount.onSet { send(TransferIntentAmountChanged(amount: $0)) },
                    currencyCode: state.currencyCode
                )
                    .focused($isAmountFocused)
            } footer: {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    if let error = state.amountError { FieldErrorText(error.message) }
                    quoteLines
                }
            }
            .plazaRowBackground()
        }
        .onAppear { isAmountFocused = true }
    }

    @ViewBuilder
    private var quoteLines: some View {
        if let quote {
            if quote.isError {
                FieldErrorText(quote.text)
            } else {
                Text(verbatim: quote.text)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
            }
        }
        if state.isRateChanged, !state.isQuoting {
            FieldErrorText(String(localized: "The rate has changed. Check the amount and send again."))
        }
        if let rate = state.rate, state.error == nil, !state.isQuoting {
            Text("Today’s rate: \(rate)")
        }
    }

    /// What arrives, or why it can't be sent.
    private var quote: Quote? {
        if state.isQuoting { return Quote(text: String(localized: "Checking the rate…")) }
        if let error = state.error { return Quote(text: error.message, isError: true) }
        return state.receive.map { Quote(text: String(localized: "Arrives: \($0)")) }
    }

    private struct Quote: Equatable {
        let text: String
        var isError = false
    }
}

private extension TransferError {
    var message: String {
        switch self {
        case .insufficientFunds: String(localized: "Not enough money on the account.")
        case .amountTooSmall: String(localized: "Too small to convert: it would arrive as nothing.")
        case .rateUnavailable: String(localized: "Today’s rate couldn’t be loaded. Check the connection and try again.")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    TransferScreen(
        state: TransferUiState(
            isLoading: false,
            accounts: [
                AccountOption(id: "a", name: "Regular account", balance: "₴ 48 210,50", currencyCode: "UAH"),
                AccountOption(id: "b", name: "Currency account", balance: "€ 1 640,00", currencyCode: "EUR"),
            ],
            fromId: "a", toId: "b", amount: "1000", amountError: nil, currencyCode: "UAH", isQuoting: false,
            receive: "€ 20,60", rate: "1 UAH = 0.0206 EUR", isRateChanged: false, error: nil, canSend: true
        ),
        send: { _ in }
    )
}
