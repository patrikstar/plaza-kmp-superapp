import PlazaDesignSystem
import Shared
import SwiftUI

typealias CardPaymentModel = KotlinScreenModel<CardPaymentUiState, any CardPaymentIntent, any CardPaymentEffect>

/// The sheet of what a card paid, from which it can be split with a group (ADR-054) — the twin of Compose `CardPaymentRoute`.
struct CardPaymentView: View {
    let transactionId: String
    @State private var model: CardPaymentModel?

    var body: some View {
        CardPaymentScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .presentationDetents([.medium, .large])
            .task {
                let model = model ?? CardPaymentModel {
                    ViewModels.shared.cardPayment(store: $0, transactionId: transactionId)
                }
                self.model = model
                await model.observe()
            }
    }
}

private extension CardPaymentUiState {
    static let loading = CardPaymentUiState(
        isLoading: true, merchant: "", amount: "", cardLast4: "", day: nil, hour: 0, minute: 0, splitGroupName: nil
    )
}

struct CardPaymentScreen: View {
    let state: CardPaymentUiState
    let send: (any CardPaymentIntent) -> Void

    var body: some View {
        NavigationStack {
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .plazaScreen(title: Text(verbatim: state.merchant), isCompact: true)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close") { send(CardPaymentIntentCloseClicked.shared) }
                    }
                }
        }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the payment")
        } else {
            List {
                Section {
                    AmountText(state.amount, direction: .neutral, accessibilityLabel: state.amount, size: .hero)
                    ValueRow(title: Text("Paid with"), value: String(localized: "Card \(state.cardLast4)"))
                    if let day = state.day {
                        ValueRow(title: Text("Date"), value: day.text(hour: state.hour, minute: state.minute))
                    }
                    if let group = state.splitGroupName { ValueRow(title: Text("In Split"), value: group) }
                }
                .plazaRowBackground()
                Section {
                    Button(state.splitGroupName == nil ? "Split with a group" : "Open the group") {
                        send(CardPaymentIntentSplitClicked.shared)
                    }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .plazaButtonRow()
                }
            }
            .plazaListStyle()
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    CardPaymentScreen(
        state: CardPaymentUiState(
            isLoading: false, merchant: "Corner Bistro", amount: "€ 32,50", cardLast4: "4821",
            day: HistoryItemDayHeader(year: 2026, month: 12, day: 27, isToday: false, isYesterday: true),
            hour: 19, minute: 40, splitGroupName: nil
        ),
        send: { _ in }
    )
}
