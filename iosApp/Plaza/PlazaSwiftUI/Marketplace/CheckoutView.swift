import PlazaDesignSystem
import Shared
import SwiftUI

typealias CheckoutModel = KotlinScreenModel<CheckoutUiState, any CheckoutIntent, any CheckoutEffect>

/// How a purchase gets to me, before I pay for it (ADR-051) — the twin of Compose `CheckoutRoute`.
struct CheckoutView: View {
    let route: MarketplaceRouteCheckout
    @State private var model: CheckoutModel?

    var body: some View {
        CheckoutScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? CheckoutModel { ViewModels.shared.checkout(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension CheckoutUiState {
    static let loading = CheckoutUiState(
        isLoading: true, title: "", price: "", coverUrl: "", sellerName: "", city: "", way: .meeting, searchText: "",
        lockers: [], locker: nil, areLockersLoading: false, haveLockersFailed: false
    )
}

struct CheckoutScreen: View {
    let state: CheckoutUiState
    let send: (any CheckoutIntent) -> Void

    // Local, as in the forms: a field whose value lags behind the keyboard drops characters.
    @State private var searchText = ""
    @FocusState private var isSearching: Bool

    private static let searchId = "search"

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Delivery"), isCompact: true)
            .plazaBottomActions(isVisible: !state.isLoading && !isSearching) {
                Button("Continue to payment") { send(CheckoutIntentPayClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canPay)
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the listing")
        } else {
            ScrollViewReader { scroll in
                List {
                    Section {
                        PlazaListRow(
                            title: Text(verbatim: state.title),
                            subtitle: Text(verbatim: "\(state.price) · \(state.sellerName)")
                        ) {
                            RowPhoto(url: state.coverUrl)
                        } trailing: {
                            EmptyView()
                        }
                        .accessibilityElement(children: .combine)
                    }
                    .plazaRowBackground()
                    Section {
                        ChoiceRow(
                            title: Text("Meet the seller"),
                            subtitle: Text("\(state.city) · arrange it in the chat"),
                            isSelected: state.way == .meeting
                        ) { send(CheckoutIntentWaySelected(way: .meeting)) }
                        ChoiceRow(
                            title: Text("Parcel locker"),
                            subtitle: Text("Delivery is free"),
                            isSelected: state.way == .locker
                        ) { send(CheckoutIntentWaySelected(way: .locker)) }
                    } header: {
                        Text("How do you want to get it?").textCase(nil)
                    }
                    .plazaRowBackground()
                    if state.way == .locker { lockers }
                }
                .plazaListStyle()
                .scrollDismissesKeyboard(.interactively)
                // The keyboard takes half of the screen, and the results are below the field: it moves to the top.
                .contentMargins(.bottom, isSearching ? 400 : 0, for: .scrollContent)
                .onChange(of: isSearching) { _, isSearching in
                    if isSearching { withAnimation { scroll.scrollTo(Self.searchId, anchor: .top) } }
                }
            }
        }
    }

    private var lockers: some View {
        Section {
            TextField("City or street", text: $searchText.onSet { send(CheckoutIntentSearchTextChanged(text: $0)) })
                .textInputAutocapitalization(.words)
                .autocorrectionDisabled()
                .submitLabel(.search)
                .focused($isSearching)
                .id(Self.searchId)
                // The search is still there after coming back from the payment.
                .onAppear { searchText = state.searchText }
            if state.haveLockersFailed {
                VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                    LockersMessage(
                        title: Text("The lockers didn’t load"), message: Text("Check your connection and try again.")
                    )
                    Button("Try again") { send(CheckoutIntentLockersRetried.shared) }
                }
            } else if state.lockers.isEmpty, state.areLockersLoading {
                ProgressView().frame(maxWidth: .infinity)
            } else if state.lockers.isEmpty {
                LockersMessage(title: Text("No lockers there"), message: Text("Try another city or street."))
            } else {
                ForEach(state.lockers, id: \.id) { locker in
                    ChoiceRow(
                        title: Text(verbatim: "\(locker.city), \(locker.address)"),
                        subtitle: Text(verbatim: locker.id),
                        isSelected: locker == state.locker
                    ) {
                        // Brings the button back.
                        isSearching = false
                        send(CheckoutIntentLockerSelected(locker: locker))
                    }
                }
            }
        } header: {
            Text("Where to?").textCase(nil)
        }
        .plazaRowBackground()
    }
}

/// One of several; the chosen one has a check mark, as in the system's own lists.
private struct ChoiceRow: View {
    let title: Text
    let subtitle: Text
    let isSelected: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: PlazaSpacing.sm) {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    title
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaTextPrimary)
                    subtitle
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "checkmark")
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.plazaBrandPrimary)
                    // Always takes its place, so the text does not move.
                    .opacity(isSelected ? 1 : 0)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct LockersMessage: View {
    let title: Text
    let message: Text

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            title.plazaTextStyle(.rowTitle).foregroundStyle(Color.plazaTextPrimary)
            message.plazaTextStyle(.caption).foregroundStyle(Color.plazaTextSecondary)
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let lockers = [
        LockerUi(id: "LVI01", city: "Lviv", address: "Svobody Avenue 28"),
        LockerUi(id: "LVI03", city: "Lviv", address: "Naukova Street 35"),
    ]
    NavigationStack {
        CheckoutScreen(
            state: CheckoutUiState(
                isLoading: false, title: "City bike with a basket", price: "₴ 6 500,00", coverUrl: "", sellerName: "Marko",
                city: "Lviv", way: .locker, searchText: "Lviv", lockers: lockers, locker: lockers[1],
                areLockersLoading: false, haveLockersFailed: false
            ),
            send: { _ in }
        )
    }
}
