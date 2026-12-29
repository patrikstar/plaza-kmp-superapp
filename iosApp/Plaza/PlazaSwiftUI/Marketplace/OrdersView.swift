import PlazaDesignSystem
import Shared
import SwiftUI

typealias OrdersModel = KotlinScreenModel<OrdersUiState, any OrdersIntent, any OrdersEffect>

/// What I have bought and sold — the twin of Compose `OrdersRoute`.
struct OrdersView: View {
    @State private var model: OrdersModel?

    var body: some View {
        OrdersScreen(
            state: model?.state ?? OrdersUiState(isLoading: true, orders: []),
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? OrdersModel { ViewModels.shared.orders(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct OrdersScreen: View {
    let state: OrdersUiState
    var refresh: PullToRefresh?
    let send: (any OrdersIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Purchases and sales"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your purchases and sales")
        } else if state.orders.isEmpty {
            ContentUnavailableView(
                "No purchases or sales yet",
                systemImage: "shippingbox",
                description: Text("What you buy or sell will be here.")
            )
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            List {
                ForEach(state.orders, id: \.id) { order in
                    Button { send(OrdersIntentOrderClicked(orderId: order.id)) } label: { OrderRow(order: order) }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
        }
    }
}

private struct OrderRow: View {
    let order: OrderItem

    var body: some View {
        PlazaListRow(
            title: Text(verbatim: order.title),
            subtitle: Text(verbatim: "\(person) · \(order.price)"),
            showsDisclosure: true
        ) {
            RowPhoto(url: order.coverUrl)
        } trailing: {
            Text(verbatim: order.needsMe ? order.nextStepText : order.status.text)
                .plazaTextStyle(.caption)
                .foregroundStyle(order.needsMe ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                .multilineTextAlignment(.trailing)
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint(Text("Open the order"))
    }

    private var person: String {
        order.isMineToSell
            ? String(localized: "To \(order.personName)")
            : String(localized: "order.from", defaultValue: "From \(order.personName)")
    }
}

extension OrderStatusUi {
    var text: String {
        switch self {
        case .paid: String(localized: "order.status.paid", defaultValue: "Paid")
        case .shipped: String(localized: "On its way")
        case .ready: String(localized: "In the locker")
        case .handedOver: String(localized: "Handed over")
        case .completed: String(localized: "order.status.completed", defaultValue: "Completed")
        case .cancelled: String(localized: "Cancelled")
        }
    }
}

private extension OrderItem {
    /// What I have to do now.
    var nextStepText: String {
        switch status {
        case .paid: isByParcel ? String(localized: "Send it") : String(localized: "Hand it over")
        case .ready: String(localized: "Collect it")
        case .shipped, .handedOver, .completed, .cancelled: String(localized: "Confirm receipt")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        OrdersScreen(
            state: OrdersUiState(isLoading: false, orders: [
                OrderItem(
                    id: "1", title: "Desk lamp", price: "₴ 450,00", coverUrl: nil, personName: "Marko",
                    isMineToSell: false, status: .handedOver, needsMe: true, isByParcel: false
                ),
                OrderItem(
                    id: "2", title: "Headphones", price: "₴ 900,00", coverUrl: nil, personName: "Sofia",
                    isMineToSell: true, status: .cancelled, needsMe: false, isByParcel: false
                ),
            ]),
            send: { _ in }
        )
    }
}
