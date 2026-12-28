import PlazaDesignSystem
import Shared
import SwiftUI

typealias CardDetailsModel = KotlinScreenModel<CardDetailsUiState, any CardDetailsIntent, any CardDetailsEffect>

/// One card — the twin of Compose `CardDetailsRoute`. The effect `FreezeChanged` has no toast here: the switch and the
/// card already show it, and iOS has no snackbar.
struct CardDetailsView: View {
    let cardId: String
    @State private var model: CardDetailsModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        CardDetailsScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Close card •••• \((overlays.dialog as? CardDetailsDialogConfirmClose)?.cardLast4 ?? "")?"),
                isPresented: overlays.presents(CardDetailsDialogConfirmClose.self, onDismiss: { model?.dismiss($0) })
            ) {
                Button("Close", role: .destructive) { model?.send(CardDetailsIntentCloseConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("It stops working for good. The money stays on the account, and the history stays too. Choose another card for whatever this one pays regularly.")
            }
            .task {
                let model = model ?? CardDetailsModel { ViewModels.shared.cardDetails(store: $0, cardId: cardId) }
                self.model = model
                await model.observe()
            }
    }
}

private extension CardDetailsUiState {
    static let loading = CardDetailsUiState(
        isLoading: true, face: nil, isRevealed: false, accountName: "", currencyCode: "", balance: ""
    )
}

struct CardDetailsScreen: View {
    let state: CardDetailsUiState
    let send: (any CardDetailsIntent) -> Void

    @State private var isFlipped = false

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Card"), isCompact: true)
            .toolbar {
                if state.face != nil {
                    ToolbarItem(placement: .primaryAction) {
                        Menu("More", systemImage: "ellipsis") {
                            Button("Close card", systemImage: "xmark.circle", role: .destructive) {
                                send(CardDetailsIntentCloseClicked.shared)
                            }
                            // The icon would take the app's color, next to red text.
                            .tint(.red)
                        }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if !state.isLoading, let face = state.face {
            details(face)
        } else {
            ProgressView("Loading the card")
        }
    }

    private func details(_ face: CardFace) -> some View {
        List {
            Section {
                Button { isFlipped.toggle() } label: { BankCardView(face: face, isFlipped: isFlipped) }
                    .buttonStyle(.plain)
                    .accessibilityHint(Text("Tap the card to see its back."))
                    .plazaButtonRow()
            } footer: {
                state.isRevealed ? Text("The details hide again in 30 seconds.") : Text("Tap the card to see its back.")
            }
            Section {
                Button { send(CardDetailsIntentRevealToggled.shared) } label: {
                    (state.isRevealed ? Text("Hide card details") : Text("Show card details"))
                        .frame(maxWidth: .infinity)
                }
            }
            .plazaRowBackground()
            Section {
                Toggle("Freeze card", isOn: Binding(
                    get: { face.isFrozen },
                    set: { _ in send(CardDetailsIntentFreezeToggled.shared) }
                ))
                .sensoryFeedback(.selection, trigger: face.isFrozen)
            } footer: {
                Text("A frozen card declines payments. Transfers between your accounts still work.")
            }
            .plazaRowBackground()
            Section("Account history") {
                Button { send(CardDetailsIntentHistoryClicked.shared) } label: {
                    PlazaListRow(
                        title: Text(verbatim: state.accountName),
                        subtitle: Text(verbatim: state.currencyCode),
                        showsDisclosure: true
                    ) {
                        AmountText(state.balance, direction: .neutral, accessibilityLabel: state.balance)
                    }
                }
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        CardDetailsScreen(
            state: CardDetailsUiState(
                isLoading: false, face: .preview, isRevealed: false, accountName: "Regular account",
                currencyCode: "UAH", balance: "₴ 48 210,50"
            ),
            send: { _ in }
        )
    }
}
