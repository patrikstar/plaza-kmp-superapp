import PlazaDesignSystem
import Shared
import SwiftUI

typealias TicketOrderModel = KotlinScreenModel<TicketOrderUiState, any TicketOrderIntent, any TicketOrderEffect>

/// The tickets of an order with their QR codes — the twin of Compose `OrderRoute` of Tickets.
struct TicketOrderView: View {
    let route: TicketsRouteOrder
    @State private var model: TicketOrderModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        TicketOrderScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(RefundAlerts(
                overlays: overlays,
                isFilm: model?.state.event?.film != nil,
                onDismiss: { model?.dismiss($0) },
                send: { model?.send($0) }
            ))
            .task {
                let model = model ?? TicketOrderModel { ViewModels.shared.ticketOrder(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension TicketOrderUiState {
    static let loading = TicketOrderUiState(
        isLoading: true, event: nil, tickets: [], total: "", status: .coming, canRefund: false
    )
}

private struct RefundAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let isFilm: Bool
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any TicketOrderIntent) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Return the tickets?"),
                isPresented: overlays.presents(TicketOrderDialogConfirmRefund.self, onDismiss: onDismiss)
            ) {
                Button("Return", role: .destructive) { send(TicketOrderIntentRefundConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                let total = (overlays.dialog as? TicketOrderDialogConfirmRefund)?.total ?? ""
                Text("\(total) will come back to your account, and the seats will be free for others.")
            }
            .alert(
                Text("It’s too late"),
                isPresented: overlays.presents(TicketOrderDialogTooLate.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                isFilm
                    ? Text("The film has begun, and the tickets can’t be returned any more.")
                    : Text("The train has left, and the tickets can’t be returned any more.")
            }
            .alert(
                Text("No account for the money"),
                isPresented: overlays.presents(TicketOrderDialogNoAccount.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                let currency = (overlays.dialog as? TicketOrderDialogNoAccount)?.currencyCode ?? ""
                Text("Open an account in \(currency) first: the money comes to it.")
            }
    }
}

struct TicketOrderScreen: View {
    let state: TicketOrderUiState
    var refresh: PullToRefresh?
    let send: (any TicketOrderIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Tickets"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the tickets")
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                    if let event = state.event { PlazaCard { EventSummary(event: event) } }
                    status
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                    ForEach(state.tickets, id: \.seatId) { ticket in
                        TicketCard(ticket: ticket, showsCode: state.status == .coming)
                    }
                    if state.canRefund {
                        Button("Return the tickets") { send(TicketOrderIntentRefundClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                    }
                }
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.bottom, PlazaSpacing.md)
            }
            .plazaRefreshable(refresh)
        }
    }

    private var isFilm: Bool { state.event?.film != nil }

    private var status: Text {
        switch state.status {
        case .coming:
            isFilm ? Text("Show the code at the entrance to the hall.") : Text("Show the code to the conductor.")
        case .past:
            isFilm ? Text("This film is over.") : Text("This trip is over.")
        case .refunded: Text("The tickets were returned, and \(state.total) is back on your account.")
        }
    }
}

private struct TicketCard: View {
    let ticket: TicketUi
    let showsCode: Bool

    var body: some View {
        PlazaCard {
            PlazaListRow(
                title: Text(verbatim: seatText(section: ticket.section, row: ticket.row, number: ticket.number)),
                subtitle: Text(verbatim: ticket.seatClass.text)
            ) {
                AmountText(ticket.price, direction: .neutral, accessibilityLabel: ticket.price)
            }
            .accessibilityElement(children: .combine)
            if showsCode, let code = ticket.qrText {
                QrCode(text: code)
                    .frame(maxWidth: .infinity)
                    .accessibilityElement()
                    .accessibilityAddTraits(.isImage)
                    .accessibilityLabel(codeLabel)
            }
        }
    }

    private var codeLabel: Text {
        guard let row = ticket.row else {
            return Text("QR code of the ticket: car \(ticket.section), seat \(ticket.number)")
        }
        return Text("QR code of the ticket: row \(row), seat \(ticket.number)")
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        TicketOrderScreen(
            state: TicketOrderUiState(
                isLoading: false, event: PreviewTickets.dayTrain, tickets: PreviewTickets.tickets, total: "₴ 1 298,00",
                status: .coming, canRefund: true
            ),
            send: { _ in }
        )
    }
}
