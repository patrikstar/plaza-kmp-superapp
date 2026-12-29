import PlazaDesignSystem
import Shared
import SwiftUI

typealias MyListingsModel = KotlinScreenModel<MyListingsUiState, any MyListingsIntent, any MyListingsEffect>

/// What I am selling — the twin of Compose `MyListingsRoute`.
struct MyListingsView: View {
    @State private var model: MyListingsModel?

    var body: some View {
        MyListingsScreen(
            state: model?.state ?? MyListingsUiState(isLoading: true, listings: []),
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? MyListingsModel { ViewModels.shared.myListings(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct MyListingsScreen: View {
    let state: MyListingsUiState
    var refresh: PullToRefresh?
    let send: (any MyListingsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("My listings"), isCompact: true)
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button("Sell something") { send(MyListingsIntentSellClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your listings")
        } else if state.listings.isEmpty {
            ContentUnavailableView(
                "You aren’t selling anything",
                systemImage: "tag",
                description: Text("Your listings will be here.")
            )
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            List {
                ForEach(state.listings, id: \.id) { item in
                    Button { send(MyListingsIntentListingClicked(listingId: item.id)) } label: { ListingRow(item: item) }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        MyListingsScreen(state: MyListingsUiState(isLoading: false, listings: ListingItem.previews), send: { _ in })
    }
}
