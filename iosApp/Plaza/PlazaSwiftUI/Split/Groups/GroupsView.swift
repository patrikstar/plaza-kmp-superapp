import PlazaDesignSystem
import Shared
import SwiftUI

/// Swift owner of the Kotlin `GroupsViewModel` (see `KotlinScreenModel`).
typealias GroupsModel = KotlinScreenModel<GroupsUiState, any GroupsIntent, any GroupsEffect>

/// Stateful entry — the twin of Compose `GroupsRoute`: owns the model, starts observation, renders `GroupsScreen`.
/// No effects to observe: tapping a group is navigation — the Kotlin ViewModel calls the shared Navigator, and
/// `AppRouter` pushes the details screen.
struct GroupsView: View {
    // Created lazily in `.task`, not as `@State private var model = GroupsModel(...)`: that initializer expression runs
    // every time the parent re-creates this struct — and inside NavigationStack that happens on every push/pop —
    // creating a Kotlin ViewModel that is thrown away immediately. `@State` keeps the first model for the view's life.
    @State private var model: GroupsModel?

    var body: some View {
        GroupsScreen(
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
        // Starts when the view appears, cancelled when it disappears (also while a pushed screen covers it);
        // the model survives and observation resumes when the view is back on top.
        .task {
            let model = model ?? GroupsModel { ViewModels.shared.groups(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

private extension GroupsUiState {
    /// Kotlin default arguments aren't visible from Swift, so the initial state is spelled out once here.
    static let loading = GroupsUiState(isLoading: true, groups: [], owedToMe: [], owedByMe: [], lostChanges: nil, invitations: [])
}

/// Stateless rendering — the twin of Compose `GroupsScreen`: state in, events out. Previews use it directly.
struct GroupsScreen: View {
    let state: GroupsUiState
    var contentError: ContentError?
    var onRetry: () -> Void = {}
    var refresh: PullToRefresh?
    let send: (any GroupsIntent) -> Void

    var body: some View {
        // The NavigationStack is RootView's: it gives the iOS large title that collapses into the bar on scroll.
        content
            .plazaScreen(title: Text("Groups"))
            .toolbar {
                if !state.isLoading {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Scan QR code", systemImage: "qrcode.viewfinder") { send(GroupsIntentScanCodeClicked.shared) }
                    }
                    ToolbarItem(placement: .primaryAction) {
                        Button("New group", systemImage: "plus") { send(GroupsIntentCreateGroupClicked.shared) }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if let contentError {
            ContentErrorView(error: contentError, onRetry: onRetry)
        } else if state.isLoading {
            // Built-in skeleton: real rows with sample data, drawn as placeholders. Compose needs hand-made bars.
            groupList(GroupsPlaceholder.items)
                .plazaLoading(accessibilityLabel: Text("Loading groups"))
        } else if state.isEmpty, state.lostChanges == nil {
            // System empty state (iOS 17): standard layout, Dynamic Type and VoiceOver out of the box.
            ContentUnavailableView {
                Label("No groups yet", systemImage: "person.3")
            } description: {
                Text("Create a group to start splitting expenses with friends.")
            } actions: {
                Button("New group") { send(GroupsIntentCreateGroupClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary))
            }
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            groupList(state.groups)
        }
    }

    private func groupList(_ groups: [GroupItem]) -> some View {
        List {
            if let lost = state.lostChanges {
                LostChangesSection(groupName: lost.groupName, isGroupGone: lost.isGroupGone) {
                    send(GroupsIntentLostChangesSeen.shared)
                }
            }
            ForEach(state.invitations, id: \.id) { InvitationSection(invitation: $0, send: send) }
            if !state.owedToMe.isEmpty || !state.owedByMe.isEmpty {
                TotalsCard(owedToMe: state.owedToMe, owedByMe: state.owedByMe)
                    // The card has its own fill and corners: the row must not add another.
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
            }
            Section {
                ForEach(groups, id: \.id) { group in
                    Button {
                        send(GroupsIntentGroupClicked(groupId: group.id))
                    } label: {
                        PlazaListRow(
                            title: Text(verbatim: group.name),
                            subtitle: Text(verbatim: withSendingState(memberCount(of: group), isUnsent: group.isUnsent)),
                            showsDisclosure: true
                        ) {
                            TintTile(name: group.name)
                        } trailing: {
                            BalanceView(balance: group.balance)
                        }
                    }
                    .accessibilityHint(Text("Opens the group"))
                }
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
        .plazaRefreshable(refresh)
    }

    /// Interpolating an Int makes the key "%lld members"; its plural forms live in Localizable.xcstrings.
    private func memberCount(of group: GroupItem) -> String {
        String(localized: "\(Int(group.memberCount)) members")
    }
}

/// Somebody asks me to join their group.
private struct InvitationSection: View {
    let invitation: InvitationItem
    let send: (any GroupsIntent) -> Void

    var body: some View {
        Section {
            VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                InvitationSummary(
                    invitedBy: invitation.invitedBy, groupName: invitation.groupName, memberCount: Int(invitation.memberCount)
                )
                HStack(spacing: PlazaSpacing.xs) {
                    Button("Decline") { send(GroupsIntentDeclineInvitationClicked(invitationId: invitation.id)) }
                    Button("Join") { send(GroupsIntentAcceptInvitationClicked(invitationId: invitation.id)) }
                }
                // A style of their own also keeps the list from pressing both with a tap on the row.
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
            }
            .padding(.vertical, PlazaSpacing.xs)
        }
        .plazaRowBackground()
    }
}

/// What friends owe me and what I owe them over all groups: one line per currency, never converted.
private struct TotalsCard: View {
    let owedToMe: [String]
    let owedByMe: [String]

    var body: some View {
        HStack(alignment: .top, spacing: PlazaSpacing.md) {
            if !owedToMe.isEmpty { column(Text("You are owed"), owedToMe) }
            if !owedByMe.isEmpty { column(Text("You owe"), owedByMe) }
        }
        .padding(PlazaSpacing.md)
        .foregroundStyle(Color.plazaOnBrand)
        .background(Color.plazaBrandPrimary, in: RoundedRectangle(cornerRadius: PlazaRadius.xl, style: .continuous))
    }

    private func column(_ label: Text, _ amounts: [String]) -> some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            label.plazaTextStyle(.label)
            ForEach(amounts, id: \.self) { amount in
                // Never break an amount over two lines: a long one gets smaller digits (ADR-010).
                Text(verbatim: amount)
                    .plazaTextStyle(.headline)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

private struct BalanceView: View {
    let balance: BalanceUi

    var body: some View {
        switch onEnum(of: balance) {
        case .youAreOwed(let owed):
            LabeledAmount(label: String(localized: "You are owed"), formattedAmount: owed.amount, direction: .positive)
        case .youOwe(let owe):
            LabeledAmount(label: String(localized: "You owe"), formattedAmount: owe.amount, direction: .negative)
        case .settled:
            Text("Settled up")
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaTextSecondary)
        }
    }
}

private enum GroupsPlaceholder {
    static let items: [GroupItem] = (1...3).map {
        GroupItem(id: "placeholder-\($0)", name: "Placeholder group", memberCount: 3, balance: BalanceUiSettled.shared, isUnsent: false)
    }
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

private let previewGroups: [GroupItem] = [
    GroupItem(id: "lviv", name: "Weekend in Lviv", memberCount: 4, balance: BalanceUiYouAreOwed(amount: "+₴ 230,00"), isUnsent: false),
    GroupItem(id: "flat", name: "Flat on Khreshchatyk", memberCount: 3, balance: BalanceUiYouOwe(amount: "\u{2212}₴ 1 450,00"), isUnsent: false),
    GroupItem(id: "bukovel", name: "Ski trip to Bukovel", memberCount: 6, balance: BalanceUiSettled.shared, isUnsent: false),
    GroupItem(id: "berlin", name: "KotlinConf Berlin", memberCount: 1, balance: BalanceUiYouAreOwed(amount: "+€ 42,50"), isUnsent: false),
]

#Preview("Content") {
    let _ = PlazaFonts.register()
    NavigationStack {
        GroupsScreen(
            state: GroupsUiState(
                isLoading: false, groups: previewGroups, owedToMe: ["₴ 230,00", "€ 42,50"], owedByMe: ["₴ 1 450,00"],
                lostChanges: nil, invitations: []
            ),
            send: { _ in }
        )
    }
}

#Preview("Invitation, lost changes") {
    let _ = PlazaFonts.register()
    NavigationStack {
        GroupsScreen(
            state: GroupsUiState(
                isLoading: false, groups: previewGroups, owedToMe: [], owedByMe: [],
                lostChanges: LostChangesUi(groupName: "Flat on Khreshchatyk", isGroupGone: false),
                invitations: [InvitationItem(id: "trip", groupName: "Ski trip to Bukovel", invitedBy: "Andrii", memberCount: 4)]
            ),
            send: { _ in }
        )
    }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: true, groups: [], owedToMe: [], owedByMe: [], lostChanges: nil, invitations: []), send: { _ in }) }
}

#Preview("Empty") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: false, groups: [], owedToMe: [], owedByMe: [], lostChanges: nil, invitations: []), send: { _ in }) }
}
