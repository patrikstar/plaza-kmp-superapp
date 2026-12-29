import PlazaDesignSystem
import Shared
import SwiftUI

typealias OrderModel = KotlinScreenModel<OrderUiState, any OrderIntent, any OrderEffect>

/// One purchase or sale: where the money is, and the next step — the twin of Compose `OrderRoute`.
struct OrderView: View {
    let route: MarketplaceRouteOrder
    @State private var model: OrderModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        OrderScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(OrderAlerts(overlays: overlays, onDismiss: { model?.dismiss($0) }, send: { model?.send($0) }))
            .task {
                let model = model ?? OrderModel { ViewModels.shared.order(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private struct OrderAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any OrderIntent) -> Void

    func body(content: Content) -> some View {
        let received = overlays.dialog as? OrderDialogConfirmReceived
        let isMineToSell = (overlays.dialog as? OrderDialogConfirmCancel)?.isMineToSell ?? false
        content
            .alert(
                Text("Pay \(received?.price ?? "") to the seller?"),
                isPresented: overlays.presents(OrderDialogConfirmReceived.self, onDismiss: onDismiss)
            ) {
                Button { send(OrderIntentReceivedConfirmed.shared) } label: {
                    // Not the "Pay" of a payment: here the money already held goes on.
                    Text(String(localized: "order.received.confirm", defaultValue: "Pay"))
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("\(received?.personName ?? "") gets the money at once, and it can’t come back.")
            }
            .alert(
                Text("Cancel it?"),
                isPresented: overlays.presents(OrderDialogConfirmCancel.self, onDismiss: onDismiss)
            ) {
                Button("Cancel it", role: .destructive) { send(OrderIntentCancelConfirmed.shared) }
                // "Cancel" next to "Cancel it" would be a riddle.
                Button("Back", role: .cancel) {}
            } message: {
                isMineToSell
                    ? Text("The money goes back to the buyer, and your listing is for sale again.")
                    : Text("The money comes back to your account.")
            }
            .alert(
                Text("The order has changed"),
                isPresented: overlays.presents(OrderDialogMovedOn.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("The other person was faster. This is how it is now.")
            }
    }
}

private extension OrderUiState {
    static let loading = OrderUiState(
        isLoading: true, title: "", price: "", coverUrl: nil, isMineToSell: false, personName: "", status: .paid,
        createdOn: nil, deadline: nil, endedBy: nil, parcel: nil, canHandOver: false, canCollect: false,
        canConfirmReceived: false, canCancel: false
    )
}

struct OrderScreen: View {
    let state: OrderUiState
    var refresh: PullToRefresh?
    let send: (any OrderIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: state.isMineToSell ? Text("Sale") : Text("Purchase"), isCompact: true)
            .plazaBottomActions(isVisible: !state.isLoading) { actions }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the order")
        } else {
            ScrollView {
                VStack(spacing: PlazaSpacing.xs) {
                    listing
                    status
                    if let parcel = state.parcel { ParcelCard(parcel: parcel) }
                    person
                    if state.canCancel {
                        Button(role: .destructive) { send(OrderIntentCancelClicked.shared) } label: {
                            state.isMineToSell ? Text("Cancel the sale") : Text("Cancel the purchase")
                        }
                        .padding(PlazaSpacing.sm)
                    }
                }
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.bottom, PlazaSpacing.md)
            }
            .plazaRefreshable(refresh)
        }
    }

    private var listing: some View {
        // Nothing to open once the listing is gone.
        let isGone = state.coverUrl == nil
        return Button { send(OrderIntentListingClicked.shared) } label: {
            PlazaCard {
                PlazaListRow(
                    title: Text(verbatim: state.title),
                    subtitle: Text(
                        verbatim: [state.price, state.createdOn?.text].compactMap(\.self).joined(separator: " · ")
                    ),
                    showsDisclosure: !isGone
                ) {
                    RowPhoto(url: state.coverUrl)
                } trailing: {
                    EmptyView()
                }
            }
        }
        .buttonStyle(.plain)
        .allowsHitTesting(!isGone)
        .accessibilityElement(children: .combine)
        .accessibilityHint(isGone ? Text(verbatim: "") : Text("Open the listing"))
    }

    private var status: some View {
        let explanation = state.explanation
        return PlazaCard {
            Text(verbatim: state.status.text)
                .plazaTextStyle(.title)
                .foregroundStyle(state.status == .completed ? Color.plazaAmountPositive : Color.plazaTextPrimary)
                .accessibilityAddTraits(.isHeader)
            Text(verbatim: explanation)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
        }
        // Read out when the other person does their step.
        .onChange(of: state.status) { _, status in
            AccessibilityNotification.Announcement("\(status.text). \(explanation)").post()
        }
    }

    private var person: some View {
        PlazaCard {
            PlazaListRow(
                title: Text(verbatim: state.personName), subtitle: state.isMineToSell ? Text("Buyer") : Text("Seller")
            ) {
                InitialAvatar(name: state.personName)
            } trailing: {
                EmptyView()
            }
            .accessibilityElement(children: .combine)
        }
    }

    @ViewBuilder
    private var actions: some View {
        Button("Write") {
            send(OrderIntentWriteClicked(text: String(localized: "Hello! It’s about “\(state.title)”.")))
        }
        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
        if let step = nextStep {
            Button { send(step.intent) } label: { Text(verbatim: step.title) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
        }
    }

    /// `nil` when it is the other person's turn, or over.
    private var nextStep: (title: String, intent: any OrderIntent)? {
        if state.canHandOver {
            let title = state.parcel == nil
                ? String(localized: "I have handed it over") : String(localized: "I have sent it")
            return (title, OrderIntentHandOverClicked.shared)
        }
        if state.canCollect { return (String(localized: "Open the locker"), OrderIntentCollectClicked.shared) }
        if state.canConfirmReceived { return (String(localized: "I have it"), OrderIntentReceivedClicked.shared) }
        return nil
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let today = MarketplaceDayUi(year: 2026, month: 12, day: 26, isToday: true, isYesterday: false)
    let later = MarketplaceDayUi(year: 2026, month: 12, day: 29, isToday: false, isYesterday: false)
    NavigationStack {
        OrderScreen(
            state: OrderUiState(
                isLoading: false, title: "City bike with a basket", price: "₴ 6 500,00", coverUrl: "", isMineToSell: false,
                personName: "Marko", status: .ready, createdOn: today, deadline: nil, endedBy: nil,
                parcel: ParcelUi(
                    number: "4821 0573 9164", lockerId: "LVI03", city: "Lviv", address: "Naukova Street 35",
                    steps: [
                        ParcelStepUi(kind: .accepted, at: MomentUi(day: today, time: "10:15")),
                        ParcelStepUi(kind: .inTransit, at: MomentUi(day: today, time: "11:40")),
                        ParcelStepUi(kind: .ready, at: MomentUi(day: today, time: "14:05")),
                        ParcelStepUi(kind: .collected, at: nil),
                    ],
                    collectBy: later
                ),
                canHandOver: false, canCollect: true, canConfirmReceived: false, canCancel: false
            ),
            send: { _ in }
        )
    }
}
