import PlazaDesignSystem
import Shared
import SwiftUI

/// Stateful entry — the twin of Compose `GroupsRoute`: owns the model, starts observation, renders `GroupsScreen`.
struct GroupsView: View {
    // Created lazily in `.task`, not as `@State private var model = GroupsModel()`: that initializer expression runs
    // every time the parent re-creates this struct — and inside NavigationStack that happens on every push/pop —
    // creating a Kotlin ViewModel that is thrown away immediately. `@State` keeps the first model for the view's life.
    @State private var model: GroupsModel?

    var body: some View {
        GroupsScreen(state: model?.state ?? .loading, onGroupTap: { model?.groupTapped(id: $0) })
            // Starts when the view appears, cancelled when it disappears (also while a pushed screen covers it);
            // the model survives and observation resumes when the view is back on top.
            .task {
                let model = model ?? GroupsModel()
                self.model = model
                await model.observeState()
            }
    }
}

private extension GroupsUiState {
    /// Kotlin default arguments aren't visible from Swift, so the initial state is spelled out once here.
    static let loading = GroupsUiState(isLoading: true, groups: [])
}

/// Stateless rendering — the twin of Compose `GroupsScreen`: state in, events out. Previews use it directly.
struct GroupsScreen: View {
    let state: GroupsUiState
    let onGroupTap: (String) -> Void

    var body: some View {
        // The NavigationStack is RootView's: it gives the iOS large title that collapses into the bar on scroll
        // (Compose: LargeTopAppBar + exitUntilCollapsedScrollBehavior).
        content
            .navigationTitle("Groups")
            .background(Color.plazaBgCanvas.ignoresSafeArea())
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            // Built-in skeleton: real rows with sample data, drawn as placeholders. Compose needs hand-made bars.
            groupList(GroupsPlaceholder.items)
                .redacted(reason: .placeholder)
                .allowsHitTesting(false)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text("Loading groups"))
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
        // iOS convention: a grouped List with disclosure chevrons (HIG), instead of Material cards.
        List(groups, id: \.id) { group in
            Button {
                onGroupTap(group.id)
            } label: {
                GroupRow(group: group)
            }
            .listRowBackground(Color.plazaSurfaceDefault)
            .accessibilityHint(Text("Opens the group"))
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
    }
}

private struct GroupRow: View {
    let group: GroupItem

    var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(group.name)
                    .plazaTextStyle(.title)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .lineLimit(2)
                // Interpolating an Int makes the key "%lld members"; its plural forms live in Localizable.xcstrings.
                Text("\(Int(group.memberCount)) members")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            Spacer(minLength: PlazaSpacing.xs)
            BalanceView(balance: group.balance)
            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.tertiary)
                .accessibilityHidden(true)
        }
        .padding(.vertical, PlazaSpacing.xxs)
    }
}

private struct BalanceView: View {
    let balance: BalanceUi

    var body: some View {
        switch onEnum(of: balance) {
        case .youAreOwed(let owed):
            labeledAmount(String(localized: "You are owed"), owed.amount, .positive)
        case .youOwe(let owe):
            labeledAmount(String(localized: "You owe"), owe.amount, .negative)
        case .settled:
            Text("Settled up")
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaTextSecondary)
        }
    }

    private func labeledAmount(_ label: String, _ amount: String, _ direction: AmountDirection) -> some View {
        VStack(alignment: .trailing, spacing: PlazaSpacing.xxs) {
            // Visible label hidden from VoiceOver: the amount's label already says it in words.
            Text(verbatim: label)
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                .accessibilityHidden(true)
            AmountText(amount, direction: direction, accessibilityLabel: "\(label) \(amount.withoutSign)")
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
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: false, groups: previewGroups), onGroupTap: { _ in }) }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: true, groups: []), onGroupTap: { _ in }) }
}

#Preview("Empty") {
    let _ = PlazaFonts.register()
    NavigationStack { GroupsScreen(state: GroupsUiState(isLoading: false, groups: []), onGroupTap: { _ in }) }
}
