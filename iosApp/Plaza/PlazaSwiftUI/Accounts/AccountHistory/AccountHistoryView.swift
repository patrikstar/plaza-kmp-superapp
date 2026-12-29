import PlazaDesignSystem
import Shared
import SwiftUI

typealias AccountHistoryModel = KotlinScreenModel<
    AccountHistoryUiState, any AccountHistoryIntent, any AccountHistoryEffect
>

/// One account's balance and history, or what one of its cards paid (ADR-029) — the twin of Compose `AccountHistoryRoute`.
/// The history is paged and has its own flow next to the state: `PagedItems` turns it into a list.
struct AccountHistoryView: View {
    let route: AccountsRouteAccountHistory
    @State private var model: AccountHistoryModel?
    @State private var items: PagedItems<any HistoryItem>?
    @State private var history = PagedItemsState<any HistoryItem>(items: [], status: .loading)

    var body: some View {
        let overlays = model?.overlays ?? .empty
        AccountHistoryScreen(
            state: model?.state ?? .loading,
            history: history,
            onShown: { items?.onShown(index: Int32($0)) },
            onRetry: { items?.retry() },
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            overlays,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .modifier(CloseAccountAlerts(
            overlays: overlays,
            onConfirm: { model?.send(AccountHistoryIntentCloseConfirmed.shared) },
            onDismiss: { model?.dismiss($0) }
        ))
        .task {
            let model = model ?? makeModel()
            self.model = model
            await model.observe()
        }
        // `items` is there once the task above has made the ViewModel. Both run only while the screen is visible.
        .task(id: items == nil) { await observePages(of: items) { history = $0 } }
    }

    private func makeModel() -> AccountHistoryModel {
        AccountHistoryModel { store in
            let viewModel = ViewModels.shared.accountHistory(store: store, route: route)
            items = ViewModels.shared.historyItems(viewModel: viewModel)
            return viewModel
        }
    }
}

private extension AccountHistoryUiState {
    static let loading = AccountHistoryUiState(
        isLoading: true, accountName: "", iban: "", balance: "", cardLast4: nil, cardName: nil, filter: .all,
        canTransfer: false, canClose: false, closedOn: nil, isSearching: false, searchText: "", period: nil,
        amountRange: nil, amountForm: nil, savings: nil
    )
}

/// Closing an account (ADR-046) or savings (ADR-055): the question, or what is in the way.
private struct CloseAccountAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onConfirm: () -> Void
    let onDismiss: (any ScreenDialog) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Close “\((overlays.dialog as? AccountHistoryDialogConfirmClose)?.accountName ?? "")”?"),
                isPresented: overlays.presents(AccountHistoryDialogConfirmClose.self, onDismiss: onDismiss)
            ) {
                Button("Close", role: .destructive, action: onConfirm)
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("All its cards stop working. This can’t be undone. The history stays under “Closed accounts”.")
            }
            .alert(
                Text("Close “\((overlays.dialog as? AccountHistoryDialogConfirmCloseSavings)?.accountName ?? "")”?"),
                isPresented: overlays.presents(AccountHistoryDialogConfirmCloseSavings.self, onDismiss: onDismiss)
            ) {
                Button("Close", role: .destructive, action: onConfirm)
                Button("Cancel", role: .cancel) {}
            } message: {
                let current = (overlays.dialog as? AccountHistoryDialogConfirmCloseSavings)?.toAccountName ?? ""
                Text("The money and what it has earned until today go to “\(current)”. This can’t be undone. The history stays under “Closed accounts”.")
            }
            .alert(
                Text("Savings in this currency are open"),
                isPresented: overlays.presents(AccountHistoryDialogSavingsOpen.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Close them first: their money comes to this account.")
            }
            .alert(
                Text("A loan is paid from this account"),
                isPresented: overlays.presents(AccountHistoryDialogLoanOpen.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Pay the loan back first: its payments come from here.")
            }
            .alert(
                Text("There is money on the account"),
                isPresented: overlays.presents(AccountHistoryDialogNotEmpty.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Move it to another account or send it to someone. An empty account can be closed.")
            }
            .alert(
                Text("A payment is on its way"),
                isPresented: overlays.presents(AccountHistoryDialogPaymentPending.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Its money may still come back. Close the account when the payment is completed.")
            }
    }
}

struct AccountHistoryScreen: View {
    let state: AccountHistoryUiState
    let history: PagedItemsState<any HistoryItem>
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    var refresh: PullToRefresh?
    let send: (any AccountHistoryIntent) -> Void

    // Local, as in the forms: SwiftUI reads both right after writing them, before Kotlin has answered.
    @State private var isSearching = false
    @State private var searchText = ""

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text(verbatim: title), isCompact: true)
            // Always there: a field that comes out with a pull makes the list jump when the refresh ends.
            .searchable(
                text: $searchText, isPresented: $isSearching, placement: .navigationBarDrawer(displayMode: .always),
                prompt: Text("Name or purpose")
            )
            .onChange(of: isSearching) { _, isSearching in
                if isSearching {
                    send(AccountHistoryIntentSearchClicked.shared)
                } else if state.isSearching {
                    // Closes the search. Without one it would leave the screen.
                    send(AccountHistoryIntentBackClicked.shared)
                }
            }
            .onChange(of: searchText) { _, text in
                // The system empties the field when the search closes: Kotlin has cleared its text itself.
                if isSearching { send(AccountHistoryIntentSearchTextChanged(text: text)) }
            }
            .toolbar {
                if state.canClose {
                    ToolbarItem(placement: .primaryAction) {
                        Menu("More", systemImage: "ellipsis") {
                            Button("Close account", systemImage: "xmark.circle", role: .destructive) {
                                send(AccountHistoryIntentCloseClicked.shared)
                            }
                            // The icon would take the app's color, next to red text.
                            .tint(.red)
                        }
                    }
                }
            }
            .formSheet(state.amountForm, onDismiss: { send(AccountHistoryIntentAmountDismissed.shared) }) { form in
                AmountForm(form: form, canClear: state.amountRange != nil, send: send)
            }
    }

    private var title: String {
        guard let last4 = state.cardLast4 else { return state.accountName }
        return state.cardName.map { "\($0) · \(last4)" } ?? String(localized: "Card \(last4)")
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the history")
        } else {
            List {
                if !state.isSearching, state.cardLast4 == nil { balance }
                filters
                HistorySections(
                    history: history, isNarrowed: state.isSearching && state.isNarrowed, onShown: onShown, onRetry: onRetry
                ) { send($0) }
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
            .listSectionSpacing(.compact)
            .safeAreaInset(edge: .bottom) { transferButton }
        }
    }

    private var balance: some View {
        Section {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text("Balance")
                AmountText(
                    state.balance,
                    direction: .neutral,
                    accessibilityLabel: "\(String(localized: "Balance")) \(state.balance)",
                    size: .hero
                )
                // To copy and give to whoever pays me.
                Text(verbatim: state.iban).textSelection(.enabled)
                if let savings = state.savings {
                    Text("\(savings.rate) a year")
                    Text("Earned this month: \(savings.earned)")
                    Text("Paid on \(savings.paidOn.longText)")
                }
                if let closedOn = state.closedOn { Text(verbatim: closedText(closedOn)) }
            }
            .plazaTextStyle(.caption)
            .foregroundStyle(Color.plazaTextSecondary)
        }
        .plazaRowBackground()
    }

    /// A card only pays, so it has no money in or out to choose from.
    @ViewBuilder
    private var filters: some View {
        if state.cardLast4 == nil || state.isSearching {
            Section {
                VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                    if state.cardLast4 == nil {
                        Picker("Filter", selection: Binding(
                            get: { state.filter },
                            set: { send(AccountHistoryIntentFilterSelected(filter: $0)) }
                        )) {
                            Text("All").tag(HistoryFilter.all)
                            Text("Money in").tag(HistoryFilter.moneyIn)
                            Text("Money out").tag(HistoryFilter.moneyOut)
                        }
                        .pickerStyle(.segmented)
                    }
                    if state.isSearching {
                        SearchChips(period: state.period, amountRange: state.amountRange, send: send)
                    }
                }
                .plazaButtonRow()
            }
        }
    }

    @ViewBuilder
    private var transferButton: some View {
        if state.canTransfer, !state.isSearching {
            Button("Transfer from this account") { send(AccountHistoryIntentTransferClicked.shared) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.vertical, PlazaSpacing.xs)
                .background(Color.plazaBgCanvas)
        }
    }
}

/// The loaded pages by day, then what the next page is doing: loading, failed (retry), or nothing more.
private struct HistorySections: View {
    let history: PagedItemsState<any HistoryItem>
    /// The list may be empty because of what was asked for, not because the account has no history.
    let isNarrowed: Bool
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    let onTap: (any AccountHistoryIntent) -> Void

    var body: some View {
        switch history.status {
        case .loading:
            ProgressView().frame(maxWidth: .infinity).plazaButtonRow()
        case .failed:
            loadError
        case .empty:
            nothing
        case .idle, .loadingMore, .moreFailed:
            ForEach(HistoryDay.group(history.items)) { day in
                Section(day.header.text) {
                    ForEach(day.rows) { row($0, on: day.header) }
                }
                .plazaRowBackground()
            }
            if history.status == .loadingMore {
                ProgressView().frame(maxWidth: .infinity).plazaButtonRow()
            } else if history.status == .moreFailed {
                loadError
            }
        }
    }

    private func row(_ row: HistoryDay.Row, on day: HistoryItemDayHeader) -> some View {
        let transaction = row.transaction
        let content = TransactionRow(transaction: transaction, subtitle: transaction.subtitle(on: day))
        return Group {
            if let intent = transaction.openIntent {
                Button { onTap(intent) } label: { content }
                    .accessibilityHint(Text("Open the payment"))
            } else {
                content
            }
        }
        // Loads the next page in time.
        .onAppear { onShown(row.index) }
    }

    private var loadError: some View {
        LoadErrorView(text: Text("The history didn’t load."), onRetry: onRetry).plazaButtonRow()
    }

    private var nothing: some View {
        ContentUnavailableView {
            isNarrowed ? Text("Nothing found") : Text("Nothing here yet")
        } description: {
            isNarrowed
                ? Text("Try other words, a longer period or another amount.")
                : Text("Transactions of this account appear here.")
        }
        .plazaButtonRow()
    }
}

/// A day of the history as a section of the list. Kotlin gives one flat list with a header before each day.
private struct HistoryDay: Identifiable {
    struct Row: Identifiable {
        /// In the flat list: what `PagedItems` counts in.
        let index: Int
        let transaction: HistoryItemTransaction

        var id: String { transaction.id }
    }

    let header: HistoryItemDayHeader
    var rows: [Row] = []

    var id: String { header.key }

    static func group(_ items: [any HistoryItem]) -> [HistoryDay] {
        var days: [HistoryDay] = []
        for (index, item) in items.enumerated() {
            switch onEnum(of: item) {
            case .dayHeader(let header):
                days.append(HistoryDay(header: header))
            case .transaction(let transaction):
                guard !days.isEmpty else { continue }
                days[days.count - 1].rows.append(Row(index: index, transaction: transaction))
            }
        }
        return days
    }
}

private extension HistoryItemTransaction {
    /// `nil` for a line with nothing more to show.
    var openIntent: (any AccountHistoryIntent)? {
        if let paymentId { return AccountHistoryIntentPaymentClicked(paymentId: paymentId) }
        return kind == .cardPayment ? AccountHistoryIntentCardPaymentClicked(transactionId: id) : nil
    }
}

extension HistoryItemTransaction {
    static let preview = HistoryItemTransaction(
        id: "1", title: "Green Basket", kind: .cardPayment, amount: "−₴ 245,00", isIncoming: false, cardLast4: "4821",
        hour: 18, minute: 29, paymentId: nil, paymentStatus: nil, isInSplit: false
    )
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        AccountHistoryScreen(
            state: AccountHistoryUiState(
                isLoading: false, accountName: "Regular account", iban: "UA90 3052 9929 9000 4149 1234 5678 9",
                balance: "₴ 48 210,50", cardLast4: nil, cardName: nil, filter: .all, canTransfer: true, canClose: true,
                closedOn: nil, isSearching: false, searchText: "", period: nil, amountRange: nil, amountForm: nil, savings: nil
            ),
            history: PagedItemsState(
                items: [
                    HistoryItemDayHeader(year: 2026, month: 12, day: 22, isToday: true, isYesterday: false),
                    HistoryItemTransaction.preview,
                ],
                status: .loadingMore
            ),
            onShown: { _ in }, onRetry: {}, send: { _ in }
        )
    }
}
