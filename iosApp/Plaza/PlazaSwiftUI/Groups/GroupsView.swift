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
            onGroupTap: { model?.send(GroupsIntentGroupClicked(groupId: $0)) }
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
    static let loading = GroupsUiState(isLoading: true, groups: [], owedToMe: [], owedByMe: [])
}

/// Stateless rendering — the twin of Compose `GroupsScreen`: state in, events out. Previews use it directly.
struct GroupsScreen: View {
    let state: GroupsUiState
    let onGroupTap: (String) -> Void

    var body: some View {
        // The NavigationStack is RootView's: it gives the iOS large title that collapses into the bar on scroll.
        content
            .plazaScreen(title: Text("Groups"))
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            // Built-in skeleton: real rows with sample data, drawn as placeholders. Compose needs hand-made bars.
            groupList(GroupsPlaceholder.items)
                .plazaLoading(accessibilityLabel: Text("Loading groups"))
        } else if state.isEmpty {
            // System empty state (iOS 17): standard layout, Dynamic Type and VoiceOver out of the box.
            ContentUnavailableView(
                "No groups yet",
                systemImage: "person.3",
                description: Text("Create a group to start splitting expenses with friends.")
            )
        } else {
            groupList(state.groups)
        }
    }

    private func groupList(_ groups: [GroupItem]) -> some View {
        List(groups, id: \.id) { group in
            Button {
                onGroupTap(group.id)
            } label: {
                PlazaListRow(
                    title: Text(verbatim: group.name),
                    // Interpolating an Int makes the key "%lld members"; its plural forms live in Localizable.xcstrings.
                    subtitle: Text("\(Int(group.memberCount)) members"),
                    showsDisclosure: true
                ) {
                    BalanceView(balance: group.balance)
                }
            }
            .plazaRowBackground()
            .accessibilityHint(Text("Opens the group"))
        }
        .plazaListStyle()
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
        GroupItem(id: "placeholder-\($0)", name: "Placeholder group", memberCount: 3, balance: BalanceUiSettled.shared)
    }
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

private let previewGroups: [GroupItem] = [
    GroupItem(id: "lviv", name: "Weekend in Lviv", memberCount: 4, balance: BalanceUiYouAreOwed(amount: "+₴ 230,00")),
    GroupItem(id: "flat", name: "Flat on Khreshchatyk", memberCount: 3, balance: BalanceUiYouOwe(amount: "\u{2212}₴ 1 450,00")),
    GroupItem(id: "bukovel", name: "Ski trip to Bukovel", memberCount: 6, balance: BalanceUiSettled.shared),
    GroupItem(id: "berlin", name: "KotlinConf Berlin", memberCount: 1, balance: BalanceUiYouAreOwed(amount: "+€ 42,50")),
]

#Preview("Content") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: false, groups: previewGroups, owedToMe: [], owedByMe: []), onGroupTap: { _ in }) }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: true, groups: [], owedToMe: [], owedByMe: []), onGroupTap: { _ in }) }
}

#Preview("Empty") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: false, groups: [], owedToMe: [], owedByMe: []), onGroupTap: { _ in }) }
}
