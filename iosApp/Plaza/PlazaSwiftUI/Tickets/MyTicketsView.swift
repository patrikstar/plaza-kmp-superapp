import PlazaDesignSystem
import Shared
import SwiftUI

typealias MyTicketsModel = KotlinScreenModel<MyTicketsUiState, any MyTicketsIntent, any MyTicketsEffect>

/// The trips to come and those that were; they open without a connection — the twin of Compose `MyTicketsRoute`.
struct MyTicketsView: View {
    @State private var model: MyTicketsModel?

    var body: some View {
        MyTicketsScreen(
            state: model?.state ?? MyTicketsUiState(isLoading: true, coming: [], past: []),
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? MyTicketsModel { ViewModels.shared.myTickets(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct MyTicketsScreen: View {
    let state: MyTicketsUiState
    var refresh: PullToRefresh?
    let send: (any MyTicketsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("My tickets"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your tickets")
        } else if state.isEmpty {
            ContentUnavailableView(
                "No tickets yet",
                systemImage: "ticket",
                description: Text("The tickets you buy are kept here and open without a connection.")
            )
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            List {
                if !state.coming.isEmpty {
                    Section("Coming") { rows(state.coming) }
                        .plazaRowBackground()
                }
                if !state.past.isEmpty {
                    Section("Past") { rows(state.past) }
                        .plazaRowBackground()
                }
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
        }
    }

    private func rows(_ orders: [TicketOrderItem]) -> some View {
        ForEach(orders, id: \.id) { order in
            Button { send(MyTicketsIntentOrderClicked(orderId: order.id)) } label: { TicketOrderRow(order: order) }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        MyTicketsScreen(
            state: MyTicketsUiState(
                isLoading: false,
                coming: [TicketOrderItem(id: "1", event: PreviewTickets.dayTrain, tickets: 2, isRefunded: false)],
                past: [TicketOrderItem(id: "2", event: PreviewTickets.dayTrain, tickets: 1, isRefunded: true)]
            ),
            send: { _ in }
        )
    }
}
