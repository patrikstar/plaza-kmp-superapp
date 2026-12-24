import PlazaDesignSystem
import Shared
import SwiftUI

typealias SettleUpModel = KotlinScreenModel<SettleUpUiState, any SettleUpIntent, any SettleUpEffect>

/// Stateful entry of the "Settle up" sheet — the twin of Compose `SettleUpRoute`.
struct SettleUpView: View {
    let route: SplitRouteSettleUp
    @State private var model: SettleUpModel?

    var body: some View {
        SettleUpScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .presentationDetents([.medium, .large])
            .task {
                let model = model ?? SettleUpModel { ViewModels.shared.settleUp(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SettleUpUiState {
    static let loading = SettleUpUiState(
        isLoading: true, from: nil, to: nil, amount: "", amountError: nil, currencyCode: "", canSave: false,
        canPayThroughBanking: false
    )
}

/// Stateless rendering — the twin of Compose `SettleUpScreen`. "Pay from Plaza Banking" comes with Banking's payments
/// (ROADMAP, "SwiftUI catch-up").
struct SettleUpScreen: View {
    let state: SettleUpUiState
    let send: (any SettleUpIntent) -> Void

    var body: some View {
        SheetScreen(
            title: Text("Settle up"),
            confirm: Text("Record"),
            canConfirm: state.canSave,
            onCancel: { send(SettleUpIntentCloseClicked.shared) },
            onConfirm: { send(SettleUpIntentSaveClicked.shared) }
        ) {
            if let from = state.from, let to = state.to, !state.isLoading {
                SettleUpFields(state: state, from: from, to: to, send: send)
            } else {
                Form { Text(verbatim: "Placeholder payment").plazaRowBackground() }
                    .plazaLoading(accessibilityLabel: Text("Loading payment"))
            }
        }
    }
}

/// Created when the content is there, so the local text starts with the suggested amount.
private struct SettleUpFields: View {
    let state: SettleUpUiState
    let from: any PersonUi
    let to: any PersonUi
    let send: (any SettleUpIntent) -> Void

    @State private var amount: String
    @FocusState private var isAmountFocused: Bool

    init(state: SettleUpUiState, from: any PersonUi, to: any PersonUi, send: @escaping (any SettleUpIntent) -> Void) {
        self.state = state
        self.from = from
        self.to = to
        self.send = send
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        Form {
            Section {
                AmountField(
                    title: "Amount",
                    text: $amount.onSet { send(SettleUpIntentAmountChanged(amount: $0)) },
                    currencyCode: state.currencyCode
                )
                    .focused($isAmountFocused)
            } header: {
                Text(verbatim: sentence)
                    .plazaTextStyle(.headline)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .textCase(nil)
            } footer: {
                VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                    if let error = state.amountError {
                        FieldErrorText(error.message)
                    }
                    Text("No money moves: Plaza only records the payment.")
                }
            }
            .plazaRowBackground()
        }
        .onAppear { isAmountFocused = true }
    }

    /// Whole sentences, not "\(from) pays \(to)" with "You" put in: the verb changes with the person.
    private var sentence: String {
        if from.isMe {
            String(localized: "You pay \(to.displayName)")
        } else if to.isMe {
            String(localized: "\(from.displayName) pays you")
        } else {
            String(localized: "\(from.displayName) pays \(to.displayName)")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    SettleUpScreen(
        state: SettleUpUiState(
            isLoading: false, from: PersonUiMember(name: "Andrii"), to: PersonUiYou.shared, amount: "173.32",
            amountError: nil, currencyCode: "UAH", canSave: true, canPayThroughBanking: false
        ),
        send: { _ in }
    )
}
