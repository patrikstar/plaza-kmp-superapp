import PlazaDesignSystem
import Shared
import SwiftUI

typealias FeedModel = KotlinScreenModel<FeedUiState, any FeedIntent, any FeedEffect>

/// Everything for sale, and the search (ADR-050) — the twin of Compose `FeedRoute`. The listings are paged and have their
/// own flow next to the state, like the history of an account.
struct FeedView: View {
    @State private var model: FeedModel?
    @State private var items: PagedItems<FeedItem>?
    @State private var listings = PagedItemsState<FeedItem>(items: [], status: .loading)

    var body: some View {
        FeedScreen(
            state: model?.state ?? .initial,
            listings: listings,
            onShown: { items?.onShown(index: Int32($0)) },
            onRetry: { items?.retry() },
            onRefresh: {
                guard let items else { return }
                // Throws only when the task is cancelled.
                try? await skie(items).refresh()
            },
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? makeModel()
            self.model = model
            await model.observe()
        }
        // `items` is there once the task above has made the ViewModel. Both run only while the screen is visible.
        .task(id: items == nil) { await observeListings() }
    }

    private func observeListings() async {
        guard let items else { return }
        // Throws only when the task is cancelled.
        async let pages: Void? = try? await skie(items).keepLoading()
        for await newListings in items.state {
            listings = newListings
        }
        _ = await pages
    }

    private func makeModel() -> FeedModel {
        FeedModel { store in
            let viewModel = ViewModels.shared.marketplaceFeed(store: store)
            items = ViewModels.shared.feedItems(viewModel: viewModel)
            return viewModel
        }
    }
}

private extension FeedUiState {
    static let initial = FeedUiState(
        isSearching: false, searchText: "", category: nil, searchNumber: 0, activeFilters: 0, isNarrowed: false,
        isSaved: false, filtersForm: nil
    )
}

struct FeedScreen: View {
    let state: FeedUiState
    let listings: PagedItemsState<FeedItem>
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    let onRefresh: () async -> Void
    let send: (any FeedIntent) -> Void

    // Local, as in the forms: SwiftUI reads both right after writing them, before Kotlin has answered.
    @State private var isSearching = false
    @State private var searchText = ""

    var body: some View {
        // The chips stay in place above the listings.
        VStack(spacing: 0) {
            QuickFilters(state: state, send: send)
            ScrollView {
                FeedGrid(state: state, listings: listings, onShown: onShown, onRetry: onRetry, send: send)
                    .padding(.horizontal, PlazaSpacing.md)
                    .padding(.bottom, PlazaSpacing.md)
            }
            .scrollDismissesKeyboard(.immediately)
            .refreshable { await onRefresh() }
            // Every new search starts from its first result.
            .id(state.searchNumber)
        }
        .plazaScreen(title: Text("Marketplace"), isCompact: true)
        // Always there: with the chips' own scroll view above the listings, a pull would not bring it out.
        .searchable(
            text: $searchText, isPresented: $isSearching, placement: .navigationBarDrawer(displayMode: .always),
            prompt: Text("What are you looking for?")
        )
        .onChange(of: isSearching) { _, isSearching in
            if isSearching {
                send(FeedIntentSearchClicked.shared)
            } else if state.isSearching {
                // Closes the search. Without one it would leave the screen.
                send(FeedIntentBackClicked.shared)
            }
        }
        .onChange(of: searchText) { _, text in
            // The system empties the field when the search closes: Kotlin has cleared its text itself.
            if isSearching { send(FeedIntentSearchTextChanged(text: text)) }
        }
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button("Purchases and sales", systemImage: "shippingbox") { send(FeedIntentOrdersClicked.shared) }
                Button("My listings", systemImage: "tag") { send(FeedIntentMyListingsClicked.shared) }
            }
        }
        .plazaBottomActions(isVisible: !state.isSearching) {
            Button("Sell something") { send(FeedIntentSellClicked.shared) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
        }
        .modifier(FiltersSheet(form: state.filtersForm, canClear: state.activeFilters > 0, send: send))
    }
}

private struct QuickFilters: View {
    let state: FeedUiState
    let send: (any FeedIntent) -> Void

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: PlazaSpacing.xs) {
                Button { send(FeedIntentFiltersClicked.shared) } label: {
                    state.activeFilters == 0 ? Text("Filters") : Text("Filters · \(Int(state.activeFilters))")
                }
                .buttonStyle(PlazaChipStyle(isSelected: state.activeFilters > 0))
                Button("All") { send(FeedIntentCategorySelected(category: nil)) }
                    .buttonStyle(PlazaChipStyle(isSelected: state.category == nil))
                ForEach(CategoryUi.allCases, id: \.self) { category in
                    Button { send(FeedIntentCategorySelected(category: category)) } label: {
                        Text(verbatim: category.text)
                    }
                    .buttonStyle(PlazaChipStyle(isSelected: category == state.category))
                }
            }
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.bottom, PlazaSpacing.xs)
        }
        .scrollIndicators(.hidden)
        // Otherwise it takes half of the screen's height.
        .fixedSize(horizontal: false, vertical: true)
    }
}

/// The pages, then what the next page is doing: loading, failed (retry), or nothing more.
private struct FeedGrid: View {
    let state: FeedUiState
    let listings: PagedItemsState<FeedItem>
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    let send: (any FeedIntent) -> Void

    /// Two tiles side by side on the narrowest phones.
    private let columns = [GridItem(.adaptive(minimum: 148), spacing: PlazaSpacing.xs, alignment: .top)]

    var body: some View {
        switch listings.status {
        case .loading:
            ProgressView().padding(PlazaSpacing.xl)
        case .failed:
            loadError
        case .empty:
            if state.isNarrowed {
                ContentUnavailableView(
                    "Nothing found", systemImage: "magnifyingglass", description: Text("Try other words or fewer filters.")
                )
            } else {
                ContentUnavailableView(
                    "Nothing for sale yet", systemImage: "tag", description: Text("Be the first: publish a listing.")
                )
            }
        case .idle, .loadingMore, .moreFailed:
            VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                if state.isSaved {
                    Text("No connection. These listings are from your last visit.")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaStatusWarning)
                }
                LazyVGrid(columns: columns, spacing: PlazaSpacing.xs) {
                    ForEach(Array(listings.items.enumerated()), id: \.element.key) { index, item in
                        Button { send(FeedIntentListingClicked(listingId: item.listing.id)) } label: {
                            ListingTile(item: item.listing)
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint(Text("Open the listing"))
                        // Loads the next page in time.
                        .onAppear { onShown(index) }
                    }
                }
                if listings.status == .loadingMore {
                    ProgressView().frame(maxWidth: .infinity).padding(PlazaSpacing.md)
                } else if listings.status == .moreFailed {
                    loadError
                }
            }
        }
    }

    private var loadError: some View {
        VStack(spacing: PlazaSpacing.xs) {
            Text("The listings didn’t load.").plazaTextStyle(.body)
            Button("Try again", action: onRetry)
        }
        .frame(maxWidth: .infinity)
        .padding(PlazaSpacing.md)
    }
}

private struct ListingTile: View {
    let item: ListingItem

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PlazaPhoto(url: item.coverUrl)
                .aspectRatio(1, contentMode: .fit)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: item.price)
                    .plazaTextStyle(.label)
                // Two lines even for a short title, so the tiles of a row end at the same height.
                Text(verbatim: item.title)
                    .plazaTextStyle(.body)
                    .lineLimit(2, reservesSpace: true)
                Text(verbatim: "\(item.city) · \(item.condition.text)")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .lineLimit(1)
            }
            .foregroundStyle(Color.plazaTextPrimary)
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(PlazaSpacing.sm)
        }
        .background(Color.plazaSurfaceDefault)
        .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        FeedScreen(
            state: FeedUiState(
                isSearching: false, searchText: "", category: nil, searchNumber: 0, activeFilters: 2, isNarrowed: true,
                isSaved: true, filtersForm: nil
            ),
            listings: PagedItemsState(items: ListingItem.previews.map { FeedItem(key: $0.id, listing: $0) }, status: .idle),
            onShown: { _ in }, onRetry: {}, onRefresh: {}, send: { _ in }
        )
    }
}
