import PlazaDesignSystem
import Shared
import SwiftUI

typealias ListingModel = KotlinScreenModel<ListingUiState, any ListingIntent, any ListingEffect>

/// One listing, somebody's or mine — the twin of Compose `ListingRoute`.
struct ListingView: View {
    let route: MarketplaceRouteListing
    @State private var model: ListingModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        ListingScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Take down “\((overlays.dialog as? ListingDialogConfirmTakeDown)?.title ?? "")”?"),
                isPresented: overlays.presents(ListingDialogConfirmTakeDown.self, onDismiss: { model?.dismiss($0) })
            ) {
                Button("Take down", role: .destructive) { model?.send(ListingIntentTakeDownConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Nobody will see it any more, and it can’t be brought back.")
            }
            .reservedAlert(isPresented: overlays.presents(ListingDialogReserved.self, onDismiss: { model?.dismiss($0) }))
            .task {
                let model = model ?? ListingModel { ViewModels.shared.listing(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

extension View {
    /// Somebody was faster than my change to the listing.
    func reservedAlert(isPresented: Binding<Bool>) -> some View {
        alert(Text("Somebody has just bought it"), isPresented: isPresented) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Their money is held for your listing, so it stays as it is. You can cancel the sale in the order.")
        }
    }
}

private extension ListingUiState {
    static let loading = ListingUiState(
        isLoading: true, title: "", price: "", descriptionText: "", category: .other, condition: .used, city: "",
        sellerName: "", isMine: false, photoUrls: [], publishedOn: nil, status: .active, orderId: nil
    )
}

struct ListingScreen: View {
    let state: ListingUiState
    var refresh: PullToRefresh?
    let send: (any ListingIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: state.isMine ? Text("My listing") : Text("Listing"), isCompact: true)
            // My own sold listing without its order has nothing to offer.
            .plazaBottomActions(isVisible: !state.isLoading && (!state.isMine || mainAction != nil)) { actions }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the listing")
        } else {
            ScrollView {
                VStack(spacing: PlazaSpacing.xs) {
                    ListingPhotos(urls: state.photoUrls)
                    details
                    PlazaCard {
                        Text(verbatim: state.descriptionText)
                            .plazaTextStyle(.body)
                            .foregroundStyle(Color.plazaTextPrimary)
                            .textSelection(.enabled)
                    }
                    if !state.isMine { seller }
                    if state.canTakeDown {
                        Button("Take down the listing", role: .destructive) { send(ListingIntentTakeDownClicked.shared) }
                            .padding(PlazaSpacing.sm)
                    }
                }
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.bottom, PlazaSpacing.md)
            }
            .plazaRefreshable(refresh)
        }
    }

    private var details: some View {
        PlazaCard {
            if let status = state.status.text {
                Text(verbatim: status)
                    .plazaTextStyle(.label)
                    .foregroundStyle(Color.plazaStatusWarning)
            }
            Text(verbatim: state.price)
                .plazaTextStyle(.headline)
            Text(verbatim: state.title)
                .plazaTextStyle(.title)
                .accessibilityAddTraits(.isHeader)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: "\(state.category.text) · \(state.condition.text)")
                Text(verbatim: [state.city, state.publishedOn?.text].compactMap(\.self).joined(separator: " · "))
            }
            .plazaTextStyle(.caption)
            .foregroundStyle(Color.plazaTextSecondary)
        }
        .foregroundStyle(Color.plazaTextPrimary)
    }

    private var seller: some View {
        PlazaCard {
            PlazaListRow(title: Text(verbatim: state.sellerName), subtitle: Text("Seller")) {
                InitialAvatar(name: state.sellerName)
            } trailing: {
                EmptyView()
            }
            .accessibilityElement(children: .combine)
        }
    }

    /// What the user most likely wants next.
    private var mainAction: (title: String, intent: any ListingIntent)? {
        if state.orderId != nil { return (String(localized: "Open the order"), ListingIntentOrderClicked.shared) }
        if state.canEdit {
            return (String(localized: "listing.edit", defaultValue: "Edit"), ListingIntentEditClicked.shared)
        }
        if state.canBuy { return (String(localized: "Buy"), ListingIntentBuyClicked.shared) }
        return nil
    }

    /// Beside it, writing to the seller.
    @ViewBuilder
    private var actions: some View {
        let main = mainAction
        if !state.isMine {
            Button {
                send(ListingIntentWriteClicked(text: String(localized: "Hello! Is “\(state.title)” still for sale?")))
            } label: {
                main == nil ? Text("Write to the seller") : Text("Write")
            }
            .buttonStyle(PlazaButtonStyle(main == nil ? .primary : .secondary, fullWidth: true))
        }
        if let main {
            Button { send(main.intent) } label: { Text(verbatim: main.title) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
        }
    }
}

/// Photos of any shape are shown whole.
private struct ListingPhotos: View {
    let urls: [String]

    @State private var page: Int? = 0

    var body: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(Array(urls.enumerated()), id: \.offset) { index, url in
                    PlazaPhoto(url: url, label: Text("Photo \(index + 1) of \(urls.count)"), contentMode: .fit)
                        .containerRelativeFrame(.horizontal)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $page)
        .scrollIndicators(.hidden)
        .aspectRatio(4 / 3, contentMode: .fit)
        .overlay(alignment: .bottomTrailing) {
            if urls.count > 1 {
                Text(verbatim: "\((page ?? 0) + 1) / \(urls.count)")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .padding(.horizontal, PlazaSpacing.sm)
                    .padding(.vertical, PlazaSpacing.xxs)
                    .background(Color.plazaSurfaceDefault, in: Capsule())
                    .padding(PlazaSpacing.sm)
                    // The photo itself says which one it is.
                    .accessibilityHidden(true)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ListingScreen(
            state: ListingUiState(
                isLoading: false, title: "City bike with a basket", price: "₴ 6 500,00",
                descriptionText: "Seven gears, new tyres. Ready to ride.", category: .sport, condition: .used, city: "Lviv",
                sellerName: "Olena", isMine: false, photoUrls: ["1", "2"],
                publishedOn: MarketplaceDayUi(year: 2026, month: 12, day: 18, isToday: false, isYesterday: false),
                status: .active, orderId: nil
            ),
            send: { _ in }
        )
    }
}
