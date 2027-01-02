import PlazaDesignSystem
import Shared
import SwiftUI

typealias OverviewModel = KotlinScreenModel<OverviewUiState, any OverviewIntent, any OverviewEffect>

/// The first tab (ADR-041): accounts and cards, and the way to every mini-app — the twin of Compose `OverviewRoute`.
struct OverviewView: View {
    @State private var model: OverviewModel?
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        OverviewScreen(
            state: model?.state ?? .loading,
            contentError: model?.overlays.contentError,
            onRetry: { model?.retryContent() },
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? OverviewModel { ViewModels.shared.bankOverview(store: $0) }
            self.model = model
            // Also after another screen: the greeting depends on the time of the day.
            model.send(OverviewIntentResumed.shared)
            await model.observe()
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { model?.send(OverviewIntentResumed.shared) }
        }
    }
}

private extension OverviewUiState {
    static let loading = OverviewUiState(
        isLoading: true, userName: nil, partOfDay: .morning, miniApps: [], slides: [], identity: nil,
        hasClosedAccounts: false, savings: [], canOpenSavings: false, loans: [],
        loanApplications: [], canGetLoan: false
    )
}

struct OverviewScreen: View {
    let state: OverviewUiState
    var contentError: ContentError?
    var onRetry: () -> Void = {}
    var refresh: PullToRefresh?
    let send: (any OverviewIntent) -> Void

    /// The page of the slider in front: what is under it follows. `nil` until the user swipes.
    @State private var frontKey: String?

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                content
            }
            .padding(.vertical, PlazaSpacing.xs)
        }
        .plazaRefreshable(refresh)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        // The header takes the place of the navigation bar.
        .safeAreaInset(edge: .top, spacing: 0) {
            PersonalHeader(name: state.firstName ?? "", partOfDay: state.partOfDay) {
                send(OverviewIntentProfileClicked.shared)
            }
        }
        .background(Color.plazaBgCanvas.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        // Not visible here: the back button of the next screen shows it.
        .navigationTitle(Text("Home"))
        .onChange(of: state.slides.map(\.key)) { old, new in keepInFront(old: old, new: new) }
    }

    private var front: (any OverviewSlide)? {
        state.slides.first { $0.key == frontKey } ?? state.slides.first
    }

    // The mini-apps are there in every state: this is the only way to them (ADR-041).
    @ViewBuilder
    private var content: some View {
        if let contentError {
            shortcuts
            ContentErrorView(error: contentError, onRetry: onRetry)
        } else if state.isLoading {
            OverviewPlaceholder()
            shortcuts
        } else if state.isEmpty {
            shortcuts
            NoAccounts(identity: state.identity) { send(OverviewIntentOpenAccountClicked.shared) }
            closedAccounts
        } else {
            OverviewSlider(slides: state.slides, frontKey: $frontKey) { send(OverviewIntentSlideClicked(key: $0)) }
            paymentButtons
            ProductsSection(state: state, send: send)
            shortcuts
            if let front, let recent = front.recent {
                RecentSection(slide: front, recent: recent, send: send)
            }
            closedAccounts
        }
    }

    /// Right under the money they move.
    private var paymentButtons: some View {
        HStack(spacing: PlazaSpacing.xs) {
            if state.canTransfer {
                Button("Transfer") { send(OverviewIntentTransferClicked(fromAccountId: front?.accountId)) }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
            }
            Button("Send") { send(OverviewIntentSendClicked(fromAccountId: front?.accountId)) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
        }
        .padding(.horizontal, PlazaSpacing.md)
    }

    private var shortcuts: some View {
        ScrollView(.horizontal) {
            HStack(alignment: .top, spacing: 0) {
                ForEach(state.miniApps, id: \.id) { app in
                    if let appearance = MiniAppAppearance(id: app.id) {
                        MiniAppShortcut(
                            title: appearance.title,
                            systemImage: appearance.systemImage,
                            tint: appearance.tint,
                            badge: Int(app.badge)
                        ) {
                            send(OverviewIntentMiniAppClicked(id: app.id))
                        }
                        .accessibilityValue(app.badge > 0 ? Text("\(Int(app.badge)) new") : Text(verbatim: ""))
                    }
                }
            }
            .padding(.horizontal, PlazaSpacing.md)
        }
        .scrollIndicators(.hidden)
    }

    /// At the very end: rarely needed, but nothing else leads to the history of a closed account.
    @ViewBuilder
    private var closedAccounts: some View {
        if state.hasClosedAccounts {
            Button("Closed accounts") { send(OverviewIntentClosedAccountsClicked.shared) }
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaTextSecondary)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
    }

    /// Something new comes to the front: the currency decides where it lands, not where the user looks. In place of a closed
    /// account comes the one before it, or else the next one, and not the "+" that moved up to its page. Twin of Compose
    /// `slideToShow`.
    private func keepInFront(old: [String], new: [String]) {
        guard !old.isEmpty else { return }
        let mine = state.slides.filter { $0 is OverviewSlideAccount || $0 is OverviewSlideCard }.map(\.key)
        if let added = mine.last(where: { !old.contains($0) }) {
            withAnimation { frontKey = added }
        } else if let frontKey, !new.contains(frontKey), let place = old.firstIndex(of: frontKey) {
            self.frontKey = old[..<place].last(where: mine.contains) ?? old[place...].first(where: mine.contains)
        }
    }
}

/// The logo's dots, a greeting and the first name (ADR-041 Amendment 2); all of it opens the profile page.
private struct PersonalHeader: View {
    let name: String
    let partOfDay: PartOfDay
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: PlazaSpacing.sm) {
                PlazaMarkDots()
                    .frame(width: 32, height: 32)
                VStack(alignment: .leading, spacing: 0) {
                    greeting
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                    // A space keeps the height until the name is read.
                    Text(verbatim: name.isEmpty ? " " : name)
                        .plazaTextStyle(.title)
                        .foregroundStyle(Color.plazaTextPrimary)
                        .lineLimit(1)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.xs)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .background(Color.plazaBgCanvas.ignoresSafeArea(edges: .top))
        .accessibilityElement(children: .combine)
        .accessibilityHint(Text("open your profile"))
    }

    private var greeting: Text {
        switch partOfDay {
        case .morning: Text("Good morning")
        case .afternoon: Text("Good afternoon")
        case .evening: Text("Good evening")
        }
    }
}

/// What happened last on the account in front, or what the card in front paid.
private struct RecentSection: View {
    let slide: any OverviewSlide
    let recent: [RecentTransaction]
    let send: (any OverviewIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            HStack(alignment: .firstTextBaseline) {
                title
                    .plazaTextStyle(.label)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                if !recent.isEmpty {
                    Button("All") { send(OverviewIntentAllRecentClicked(key: slide.key)) }
                        .plazaTextStyle(.label)
                }
            }
            if recent.isEmpty {
                PlazaCard {
                    nothing
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                }
            } else {
                PlazaRowGroup(recent, id: \.transaction.id) { item in
                    Button {
                        send(OverviewIntentRecentClicked(key: slide.key, transactionId: item.transaction.id))
                    } label: {
                        TransactionRow(transaction: item.transaction, subtitle: item.subtitle)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(.horizontal, PlazaSpacing.md)
    }

    private var title: Text {
        if let account = slide as? OverviewSlideAccount { Text("Recent on \(account.name)") } else { Text("Paid with this card") }
    }

    private var nothing: Text {
        slide is OverviewSlideCard ? Text("No payments with this card yet") : Text("Nothing on this account yet")
    }
}

/// The first account comes from the identity check (ADR-037).
private struct NoAccounts: View {
    let identity: IdentityStatus?
    let onOpen: () -> Void

    var body: some View {
        ContentUnavailableView {
            Label("No accounts yet", systemImage: "building.columns")
        } description: {
            switch identity {
            case .confirmed: Text("The bank knows who you are: you can open an account.")
            case .inReview: Text("The bank is checking your details. Your first account will show up here.")
            case .unconfirmed, nil:
                Text("Tell the bank who you are, and it opens your first account: with a welcome bonus.")
            }
        } actions: {
            Button(action: onOpen) {
                switch identity {
                case .confirmed: Text("Open an account")
                case .inReview: Text("Show the status")
                case .unconfirmed, nil: Text("Confirm your identity")
                }
            }
            .buttonStyle(PlazaButtonStyle(.primary))
        }
    }
}

private struct OverviewPlaceholder: View {
    var body: some View {
        RoundedRectangle(cornerRadius: PlazaRadius.xl, style: .continuous)
            .fill(Color.plazaSurfaceMuted)
            .frame(height: 200)
            .padding(.horizontal, PlazaSpacing.md)
            .accessibilityElement()
            .accessibilityLabel(Text("Loading your accounts"))
    }
}

/// `nil` for a mini-app without SwiftUI screens yet.
private struct MiniAppAppearance {
    let title: String
    let systemImage: String
    let tint: PlazaTint

    init?(id: String) {
        switch id {
        case SplitMiniApp.shared.ID:
            // The name of the mini-app, the same in every language.
            title = "Split"
            systemImage = "person.2"
            tint = .coral
        case RatesMiniApp.shared.ID:
            title = String(localized: "Exchange rates")
            systemImage = "arrow.left.arrow.right"
            tint = .mint
        case KycMiniApp.shared.ID:
            title = String(localized: "Identity check")
            systemImage = "person.text.rectangle"
            tint = .pink
        case BudgetMiniApp.shared.ID:
            title = String(localized: "Budget")
            systemImage = "chart.pie"
            tint = .amber
        case MarketplaceMiniApp.shared.ID:
            title = String(localized: "Marketplace")
            systemImage = "storefront"
            tint = .indigo
        case SubscriptionsMiniApp.shared.ID:
            title = String(localized: "Subscriptions")
            systemImage = "arrow.triangle.2.circlepath"
            tint = .sky
        case TicketsMiniApp.shared.ID:
            title = String(localized: "Tickets")
            systemImage = "ticket"
            tint = .mint
        default:
            return nil
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let recent = [
        RecentTransaction(
            day: HistoryItemDayHeader(year: 2026, month: 12, day: 22, isToday: false, isYesterday: true),
            transaction: .preview
        ),
    ]
    NavigationStack {
        OverviewScreen(
            state: OverviewUiState(
                isLoading: false, userName: "Olena Koval", partOfDay: .morning, miniApps: [MiniAppItem(id: SplitMiniApp.shared.ID, badge: 0)],
                slides: [
                    OverviewSlideAccount(
                        accountId: "a", name: "Regular account", iban: "UA90 … 6789", balance: "₴ 48 210,50",
                        currencyCode: "UAH", recent: recent
                    ),
                    OverviewSlideOpenAccount.shared,
                    OverviewSlideCard(
                        face: .preview, accountId: "a", accountName: "Regular account", currencyCode: "UAH", recent: []
                    ),
                    OverviewSlideIssueCard.shared,
                ],
                identity: .confirmed, hasClosedAccounts: true,
                savings: [SavingsItem(accountId: "s", name: "Savings", rate: "10%", balance: "₴ 25 400,00")],
                canOpenSavings: true,
                loans: [
                    LoanItem(
                        id: "l", owed: "₴ 51 052,84", due: "₴ 5 673,58", on: DateUi(year: 2026, month: 12, day: 5),
                        status: .overdue
                    ),
                ],
                loanApplications: [LoanApplicationItem(id: "a", amount: "€ 500,00", isOffer: true)],
                canGetLoan: true
            ),
            send: { _ in }
        )
    }
}
