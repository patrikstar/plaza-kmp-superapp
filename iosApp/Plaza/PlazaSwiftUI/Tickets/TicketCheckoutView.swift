import PlazaDesignSystem
import Shared
import SwiftUI

typealias TicketCheckoutModel = KotlinScreenModel<
    TicketCheckoutUiState, any TicketCheckoutIntent, any TicketCheckoutEffect
>

/// Paying for the seats I hold — the twin of Compose `CheckoutRoute` of Tickets.
struct TicketCheckoutView: View {
    let route: TicketsRouteCheckout
    @State private var model: TicketCheckoutModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        TicketCheckoutScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(CheckoutAlerts(overlays: overlays, onDismiss: { model?.dismiss($0) }, send: { model?.send($0) }))
            .task {
                let model = model ?? TicketCheckoutModel { ViewModels.shared.ticketCheckout(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension TicketCheckoutUiState {
    static let loading = TicketCheckoutUiState(
        isLoading: true, event: nil, tickets: [], total: "", currencyCode: "", secondsLeft: 0, cards: [], cardId: nil
    )
}

private struct CheckoutAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any TicketCheckoutIntent) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Give up the seats?"),
                isPresented: overlays.presents(TicketCheckoutDialogConfirmLeave.self, onDismiss: onDismiss)
            ) {
                Button("Give up", role: .destructive) { send(TicketCheckoutIntentLeaveConfirmed.shared) }
                Button("Stay", role: .cancel) {}
            } message: {
                Text("Other people will be able to take them.")
            }
            .alert(
                Text("The time is over"),
                isPresented: overlays.presents(TicketCheckoutDialogTimeOver.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) { send(TicketCheckoutIntentTimeOverConfirmed.shared) }
            } message: {
                Text("The seats are free again, and nothing was paid. Choose them once more.")
            }
            .alert(
                Text("Not enough money"),
                isPresented: overlays.presents(TicketCheckoutDialogNotEnoughMoney.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Choose another card, or add money to this account.")
            }
            .alert(
                Text("The card is frozen"),
                isPresented: overlays.presents(TicketCheckoutDialogCardFrozen.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Unfreeze it in the bank, or choose another one.")
            }
            .alert(
                Text("This card can’t pay"),
                isPresented: overlays.presents(TicketCheckoutDialogCardUnusable.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("It was closed meanwhile. Choose another one.")
            }
    }
}

struct TicketCheckoutScreen: View {
    let state: TicketCheckoutUiState
    let send: (any TicketCheckoutIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text(String(localized: "tickets.payment", defaultValue: "Payment")), isCompact: true)
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button("Pay \(state.total)") { send(TicketCheckoutIntentPayClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(state.cardId == nil)
            }
            // Leaving gives the seats up.
            .asksBeforeLeaving(!state.isLoading) { send(TicketCheckoutIntentBackClicked.shared) }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your order")
        } else {
            List {
                Section {
                    if let event = state.event { EventSummary(event: event) }
                } header: {
                    Text("Pay within \(countdownText(seconds: state.secondsLeft))")
                        .plazaTextStyle(.title)
                        .monospacedDigit()
                        .foregroundStyle(Color.plazaTextPrimary)
                        .textCase(nil)
                }
                .plazaRowBackground()
                Section { seats }
                    .plazaRowBackground()
                Section {
                    cards
                } header: {
                    Text("Card").textCase(nil)
                } footer: {
                    Text("You can return the tickets until the train leaves.")
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
        }
    }

    @ViewBuilder
    private var seats: some View {
        ForEach(state.tickets, id: \.seatId) { ticket in
            PlazaListRow(
                title: Text(verbatim: seatText(section: ticket.section, row: ticket.row, number: ticket.number)),
                subtitle: Text(verbatim: ticket.seatClass.text)
            ) {
                AmountText(ticket.price, direction: .neutral, accessibilityLabel: ticket.price)
            }
            .accessibilityElement(children: .combine)
        }
        HStack {
            Text("Total")
                .plazaTextStyle(.rowTitle)
                .foregroundStyle(Color.plazaTextPrimary)
            Spacer()
            AmountText(state.total, direction: .neutral, accessibilityLabel: state.total)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private var cards: some View {
        if state.cards.isEmpty {
            Text("You have no card in \(state.currencyCode) that can pay. Open one in the bank, or unfreeze it.")
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaStatusWarning)
        } else {
            ForEach(state.cards, id: \.id) { card in
                ChoiceRow(
                    title: Text(verbatim: [card.name, card.number].compactMap(\.self).joined(separator: " ")),
                    isSelected: card.id == state.cardId
                ) { send(TicketCheckoutIntentCardSelected(cardId: card.id)) }
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        TicketCheckoutScreen(
            state: TicketCheckoutUiState(
                isLoading: false, event: PreviewTickets.dayTrain, tickets: PreviewTickets.tickets, total: "₴ 1 298,00",
                currencyCode: "UAH", secondsLeft: 581,
                cards: [
                    PayingCardItem(id: "1", number: "•••• 4826", name: nil),
                    PayingCardItem(id: "2", number: "•••• 7708", name: "Online"),
                ],
                cardId: "1"
            ),
            send: { _ in }
        )
    }
}
