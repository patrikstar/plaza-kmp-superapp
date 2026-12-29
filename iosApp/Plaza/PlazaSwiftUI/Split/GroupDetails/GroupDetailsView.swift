import PlazaDesignSystem
import Shared
import SwiftUI

/// Swift owner of the Kotlin `GroupDetailsViewModel` (see `KotlinScreenModel`).
typealias GroupDetailsModel = KotlinScreenModel<GroupDetailsUiState, any GroupDetailsIntent, any GroupDetailsEffect>

/// Stateful entry — the twin of Compose `GroupDetailsRoute`. `groupId` goes to Kotlin as a runtime parameter
/// (`@InjectedParam` in the ViewModel). Back is the system back button / swipe, synced through AppRouter;
/// everything else is an intent (the ViewModel opens the sheets through the Navigator).
struct GroupDetailsView: View {
    let groupId: String
    // Lazy for the same reason as in `GroupsView`: NavigationStack re-creates destination structs often.
    @State private var model: GroupDetailsModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        GroupDetailsScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(GroupDetailsDialogs(
                overlays: overlays,
                onDismiss: { model?.dismiss($0) },
                send: { model?.send($0) }
            ))
            .task {
                let model = model ?? GroupDetailsModel { ViewModels.shared.groupDetails(store: $0, groupId: groupId) }
                self.model = model
                await model.observe()
            }
    }
}

private extension GroupDetailsUiState {
    static let loading = GroupDetailsUiState(
        isLoading: true, name: "", balance: BalanceUiSettled.shared, members: [], transfers: [], expenses: [], settlements: [],
        hasLostChanges: false
    )
}

/// Stateless rendering — the twin of Compose `GroupDetailsScreen`. Previews use it directly.
struct GroupDetailsScreen: View {
    let state: GroupDetailsUiState
    var refresh: PullToRefresh?
    var send: (any GroupDetailsIntent) -> Void = { _ in }

    var body: some View {
        content
            .plazaScreen(title: Text(verbatim: state.name))
            .toolbar {
                // Only for a group that exists and is shown.
                if !state.isLoading {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Add expense", systemImage: "plus") { send(GroupDetailsIntentAddExpenseClicked.shared) }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            details(GroupDetailsPlaceholder.state)
                .plazaLoading(accessibilityLabel: Text("Loading group"))
        } else {
            details(state)
        }
    }

    private func details(_ state: GroupDetailsUiState) -> some View {
        List {
            if state.hasLostChanges {
                LostChangesSection(groupName: state.name, isGroupGone: false) {
                    send(GroupDetailsIntentLostChangesSeen.shared)
                }
            }

            Section {
                BalanceHeader(balance: state.balance)
            }
            .plazaRowBackground()

            transfersSection(state.transfers)
            membersSection(state.members)
            expensesSection(state)

            if !state.settlements.isEmpty {
                Section("Payments") {
                    ForEach(state.settlements, id: \.id) { settlement in
                        SettlementRow(settlement: settlement)
                            .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                                if settlement.canDelete {
                                    // Not `role: .destructive`, as in `membersSection`.
                                    Button("Delete", systemImage: "trash") {
                                        send(GroupDetailsIntentDeletePaymentClicked(settlementId: settlement.id))
                                    }
                                    .tint(.red)
                                }
                            }
                    }
                }
                .plazaRowBackground()
            }

            Section {
                Button("Leave group", role: .destructive) { send(GroupDetailsIntentLeaveClicked.shared) }
                    .frame(maxWidth: .infinity)
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
        .plazaRefreshable(refresh)
    }

    private func transfersSection(_ transfers: [TransferItem]) -> some View {
        Section("Who pays whom") {
            if transfers.isEmpty {
                Text("Everyone is settled up")
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            // One suggested transfer for each pair of people.
            ForEach(transfers, id: \.pair) { transfer in
                Button {
                    send(GroupDetailsIntentTransferClicked(fromId: transfer.fromId, toId: transfer.toId))
                } label: {
                    TransferRow(transfer: transfer)
                }
                .accessibilityHint(Text("Settle up"))
            }
        }
        .plazaRowBackground()
    }

    private func membersSection(_ members: [MemberItem]) -> some View {
        Section("Members") {
            ForEach(members, id: \.id) { member in
                MemberRow(member: member, send: send)
                    // A swipe is the iOS way to remove a row; VoiceOver lists it among the row's actions.
                    .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                        if member.canRemove {
                            // Not `role: .destructive`: List would take the row away before the user confirms.
                            Button("Remove", systemImage: "person.badge.minus") {
                                send(GroupDetailsIntentRemoveMemberClicked(memberId: member.id))
                            }
                            .tint(.red)
                        }
                    }
            }
            Button("Add member", systemImage: "person.badge.plus") {
                send(GroupDetailsIntentAddMemberClicked.shared)
            }
            Button("QR code", systemImage: "qrcode") { send(GroupDetailsIntentShowCodeClicked.shared) }
        }
        .plazaRowBackground()
    }

    private func expensesSection(_ state: GroupDetailsUiState) -> some View {
        Section("Expenses") {
            if state.hasNoExpenses {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    Text("No expenses yet")
                        .plazaTextStyle(.title)
                        .foregroundStyle(Color.plazaTextPrimary)
                    Text("Add the first one: who paid, and how to split it.")
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            } else {
                ForEach(state.expenses, id: \.id) { expense in
                    Button {
                        send(GroupDetailsIntentExpenseClicked(expenseId: expense.id))
                    } label: {
                        ExpenseRow(expense: expense)
                    }
                    .accessibilityHint(Text("Edit expense"))
                }
                if state.canMoveToBudget {
                    Button("Move my shares to Budget") { send(GroupDetailsIntentMoveToBudgetClicked.shared) }
                }
            }
        }
        .plazaRowBackground()
    }
}

private extension TransferItem {
    var pair: String { "\(fromId)-\(toId)" }
}

/// The answer to "where do I stand in this group?" — the biggest thing on screen.
private struct BalanceHeader: View {
    let balance: BalanceUi

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            switch onEnum(of: balance) {
            case .youAreOwed(let owed):
                hero(String(localized: "You are owed"), owed.amount, .positive)
            case .youOwe(let owe):
                hero(String(localized: "You owe"), owe.amount, .negative)
            case .settled:
                Text("Settled up")
                    .plazaTextStyle(.headline)
                    .foregroundStyle(Color.plazaTextPrimary)
            }
        }
        .padding(.vertical, PlazaSpacing.xs)
    }

    private func hero(_ label: String, _ amount: String, _ direction: AmountDirection) -> some View {
        LabeledAmount(label: label, formattedAmount: amount, direction: direction, size: .hero, alignment: .leading)
    }
}

/// Tapping one who is only a name invites them; tapping an invited one takes that back.
private struct MemberRow: View {
    let member: MemberItem
    let send: (any GroupDetailsIntent) -> Void

    private var name: String { member.isMe ? String(localized: "You") : member.name }

    var body: some View {
        if member.status == .nameOnly {
            Button { send(GroupDetailsIntentInviteMemberClicked(memberId: member.id)) } label: { content }
                .accessibilityHint(Text("Invite \(name) to Plaza"))
        } else if member.canWithdraw {
            Button { send(GroupDetailsIntentWithdrawInvitationClicked(memberId: member.id)) } label: { content }
                .accessibilityHint(Text("Take the invitation back"))
        } else {
            content
        }
    }

    private var content: some View {
        HStack(spacing: PlazaSpacing.sm) {
            InitialAvatar(name: name)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: name)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                status?
                    .plazaTextStyle(.caption)
                    .foregroundStyle(member.status == .nameOnly ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
            }
            .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
            Spacer(minLength: PlazaSpacing.xs)
            switch onEnum(of: member.balance) {
            case .youAreOwed(let owed):
                AmountText(owed.amount, direction: .positive, accessibilityLabel: owed.amount)
            case .youOwe(let owe):
                AmountText(owe.amount, direction: .negative, accessibilityLabel: owe.amount)
            case .settled:
                EmptyView()
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var status: Text? {
        switch member.status {
        case .owner: Text("Owner")
        case .joined: nil
        case .invited: Text("Invited")
        case .nameOnly: Text("Invite")
        }
    }
}

/// A suggested payment that settles the group: "Andrii → Olena".
private struct TransferRow: View {
    let transfer: TransferItem

    var body: some View {
        let from = transfer.from.displayName
        let to = transfer.to.displayName
        HStack(spacing: PlazaSpacing.xs) {
            Text(verbatim: "\(from) → \(to)")
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
            Spacer(minLength: PlazaSpacing.xs)
            AmountText(transfer.amount, direction: .neutral, accessibilityLabel: transfer.amount)
            DisclosureChevron()
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("\(from) pays \(to) \(transfer.amount)"))
    }
}

private struct SettlementRow: View {
    let settlement: SettlementItem

    var body: some View {
        HStack {
            Text(verbatim: withSendingState(sentence, isUnsent: settlement.isUnsent))
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
            Spacer(minLength: PlazaSpacing.xs)
            AmountText(settlement.amount, direction: .neutral, accessibilityLabel: settlement.amount)
        }
        .accessibilityElement(children: .combine)
    }

    private var sentence: String {
        if settlement.from.isMe {
            String(localized: "You paid \(settlement.to.displayName)")
        } else if settlement.to.isMe {
            String(localized: "\(settlement.from.displayName) paid you")
        } else {
            String(localized: "\(settlement.from.displayName) paid \(settlement.to.displayName)")
        }
    }
}

private struct ExpenseRow: View {
    let expense: ExpenseItem

    var body: some View {
        PlazaListRow(title: Text(verbatim: expense.title), subtitle: Text(verbatim: subtitle)) {
            TintTile(name: expense.title)
        } trailing: {
            AmountText(expense.amount, direction: .neutral, accessibilityLabel: expense.amount)
        }
        // One VoiceOver element: "Hotel, 2 nights, Paid by you, ₴ 1 600,00".
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "\(expense.title), \(subtitle), \(expense.amount)"))
    }

    private var subtitle: String {
        let people = [paidBy, changedBy].compactMap(\.self).joined(separator: " · ")
        return withSendingState(people, isUnsent: expense.isUnsent)
    }

    private var paidBy: String {
        switch onEnum(of: expense.paidBy) {
        case .you: String(localized: "Paid by you")
        case .member(let member): String(localized: "Paid by \(member.name)")
        }
    }

    private var changedBy: String? {
        guard let person = expense.changedBy else { return nil }
        return switch onEnum(of: person) {
        case .you: String(localized: "changed by you")
        case .member(let member): String(localized: "changed by \(member.name)")
        }
    }
}

private enum GroupDetailsPlaceholder {
    static let state = GroupDetailsUiState(
        isLoading: false,
        name: "",
        balance: BalanceUiYouAreOwed(amount: "+₴ 000,00"),
        members: (1...3).map { MemberItem(id: "m\($0)", name: "Member", isMe: false, canRemove: false, balance: BalanceUiSettled.shared, status: .nameOnly, canWithdraw: false) },
        transfers: [],
        expenses: (1...3).map {
            ExpenseItem(id: "e\($0)", title: "Placeholder expense", amount: "₴ 000,00", paidBy: PersonUiYou.shared, isUnsent: false, changedBy: nil)
        },
        settlements: [],
        hasLostChanges: false
    )
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

private let previewState = GroupDetailsUiState(
    isLoading: false,
    name: "Weekend in Lviv",
    balance: BalanceUiYouAreOwed(amount: "+₴ 230,00"),
    members: [
        MemberItem(id: "me", name: "Dmytro", isMe: true, canRemove: false, balance: BalanceUiSettled.shared, status: .owner, canWithdraw: false),
        MemberItem(id: "andrii", name: "Andrii", isMe: false, canRemove: false, balance: BalanceUiSettled.shared, status: .nameOnly, canWithdraw: false),
        MemberItem(id: "olena", name: "Olena", isMe: false, canRemove: true, balance: BalanceUiSettled.shared, status: .joined, canWithdraw: false),
        MemberItem(id: "taras", name: "Taras", isMe: false, canRemove: true, balance: BalanceUiSettled.shared, status: .invited, canWithdraw: true),
    ],
    transfers: [
        TransferItem(
            fromId: "andrii", from: PersonUiMember(name: "Andrii"), toId: "me", to: PersonUiYou.shared, amount: "₴ 230,00"
        ),
    ],
    expenses: [
        ExpenseItem(id: "3", title: "Museum tickets", amount: "₴ 1 200,00", paidBy: PersonUiMember(name: "Taras"), isUnsent: false, changedBy: nil),
        ExpenseItem(id: "2", title: "Dinner at the market square", amount: "₴ 2 680,00", paidBy: PersonUiMember(name: "Olena"), isUnsent: true, changedBy: PersonUiMember(name: "Taras")),
        ExpenseItem(id: "1", title: "Hotel, 2 nights", amount: "₴ 1 600,00", paidBy: PersonUiYou.shared, isUnsent: false, changedBy: nil),
    ],
    settlements: [
        SettlementItem(id: "s1", from: PersonUiMember(name: "Taras"), to: PersonUiYou.shared, amount: "₴ 400,00", isUnsent: false, canDelete: false),
    ],
    hasLostChanges: false
)

#Preview("Content") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupDetailsScreen(state: previewState) }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupDetailsScreen(state: .loading) }
}
