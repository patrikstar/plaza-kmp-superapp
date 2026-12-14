import PlazaDesignSystem
import Shared
import SwiftUI

/// Swift owner of the Kotlin `GroupDetailsViewModel` (see `KotlinScreenModel`).
typealias GroupDetailsModel = KotlinScreenModel<GroupDetailsUiState, any GroupDetailsIntent, any GroupDetailsEffect>

/// Stateful entry — the twin of Compose `GroupDetailsRoute`. `groupId` goes to Kotlin as a runtime parameter
/// (`@InjectedParam` in the ViewModel). Back is the system back button / swipe, synced through AppRouter;
/// the toolbar's "Add expense" sends an intent (the ViewModel opens the sheet through the Navigator).
struct GroupDetailsView: View {
    let groupId: String
    // Lazy for the same reason as in `GroupsView`: NavigationStack re-creates destination structs often.
    @State private var model: GroupDetailsModel?

    var body: some View {
        GroupDetailsScreen(state: model?.state ?? .loading, onAddExpense: {
            model?.send(GroupDetailsIntentAddExpenseClicked.shared)
        })
            .plazaOverlays(model?.overlays ?? .empty, onDismiss: { model?.dismiss($0) })
            .task {
                let model = model ?? GroupDetailsModel { ViewModels.shared.groupDetails(store: $0, groupId: groupId) }
                self.model = model
                await model.observe()
            }
    }
}

private extension GroupDetailsUiState {
    static let loading = GroupDetailsUiState(
        isLoading: true, isNotFound: false, name: "", balance: BalanceUiSettled.shared, members: [], expenses: []
    )
}

/// Stateless rendering — the twin of Compose `GroupDetailsScreen`. Previews use it directly.
struct GroupDetailsScreen: View {
    let state: GroupDetailsUiState
    var onAddExpense: () -> Void = {}

    var body: some View {
        content
            .plazaScreen(title: Text(verbatim: state.name))
            .toolbar {
                // Only for a group that exists and is shown.
                if !state.isLoading && !state.isNotFound {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Add expense", systemImage: "plus", action: onAddExpense)
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            details(GroupDetailsPlaceholder.state)
                .plazaLoading(accessibilityLabel: Text("Loading group"))
        } else if state.isNotFound {
            ContentUnavailableView(
                "Group not found",
                systemImage: "person.3.sequence",
                description: Text("It may have been deleted on another device.")
            )
        } else {
            details(state)
        }
    }

    private func details(_ state: GroupDetailsUiState) -> some View {
        List {
            Section {
                BalanceHeader(balance: state.balance)
            }
            .plazaRowBackground()

            Section("Members") {
                ForEach(state.members, id: \.id) { member in
                    MemberRow(member: member)
                }
            }
            .plazaRowBackground()

            Section("Expenses") {
                if state.hasNoExpenses {
                    Text("No expenses yet")
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                } else {
                    ForEach(state.expenses, id: \.id) { expense in
                        ExpenseRow(expense: expense)
                    }
                }
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
    }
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

private struct MemberRow: View {
    let member: MemberItem

    var body: some View {
        let name = member.isMe ? String(localized: "You") : member.name
        HStack(spacing: PlazaSpacing.sm) {
            InitialAvatar(name: name)
            Text(verbatim: name)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
        }
    }
}

private struct ExpenseRow: View {
    let expense: ExpenseItem

    var body: some View {
        let paidBy: String = switch onEnum(of: expense.paidBy) {
        case .you: String(localized: "Paid by you")
        case .member(let member): String(localized: "Paid by \(member.name)")
        }
        PlazaListRow(title: Text(verbatim: expense.title), subtitle: Text(verbatim: paidBy)) {
            AmountText(expense.amount, direction: .neutral, accessibilityLabel: expense.amount)
        }
        // One VoiceOver element: "Hotel, 2 nights, Paid by you, ₴ 1 600,00".
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "\(expense.title), \(paidBy), \(expense.amount)"))
    }
}

private enum GroupDetailsPlaceholder {
    static let state = GroupDetailsUiState(
        isLoading: false,
        isNotFound: false,
        name: "",
        balance: BalanceUiYouAreOwed(amount: "+₴ 000,00"),
        members: (1...3).map { MemberItem(id: "m\($0)", name: "Member", isMe: false) },
        expenses: (1...3).map {
            ExpenseItem(id: "e\($0)", title: "Placeholder expense", amount: "₴ 000,00", paidBy: PayerUiYou.shared)
        }
    )
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

private let previewState = GroupDetailsUiState(
    isLoading: false,
    isNotFound: false,
    name: "Weekend in Lviv",
    balance: BalanceUiYouAreOwed(amount: "+₴ 230,00"),
    members: [
        MemberItem(id: "me", name: "Dmytro", isMe: true),
        MemberItem(id: "andrii", name: "Andrii", isMe: false),
        MemberItem(id: "olena", name: "Olena", isMe: false),
        MemberItem(id: "taras", name: "Taras", isMe: false),
    ],
    expenses: [
        ExpenseItem(id: "3", title: "Museum tickets", amount: "₴ 1 200,00", paidBy: PayerUiMember(name: "Taras")),
        ExpenseItem(id: "2", title: "Dinner at the market square", amount: "₴ 2 680,00", paidBy: PayerUiMember(name: "Olena")),
        ExpenseItem(id: "1", title: "Hotel, 2 nights", amount: "₴ 1 600,00", paidBy: PayerUiYou.shared),
    ]
)

#Preview("Content") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupDetailsScreen(state: previewState) }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupDetailsScreen(state: .loading) }
}

#Preview("Not found") {
    let _ = PlazaFonts.register()
    NavigationStack {
        GroupDetailsScreen(state: GroupDetailsUiState(
            isLoading: false, isNotFound: true, name: "", balance: BalanceUiSettled.shared, members: [], expenses: []
        ))
    }
}
