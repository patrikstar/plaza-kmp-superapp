import PlazaDesignSystem
import Shared
import SwiftUI

/// Stateful entry — the twin of Compose `GroupsRoute`: owns the model, starts observation, renders `GroupsScreen`.
struct GroupsView: View {
    // `@State` keeps ONE model for the view's identity. Pitfall: the initializer expression is evaluated every time
    // the parent re-creates this struct (extra models are created and thrown away immediately). Fine for a root
    // screen; for screens created often, create the model lazily in `.task` instead.
    @State private var model = GroupsModel()

    var body: some View {
        GroupsScreen(state: model.state, toast: model.toast, onGroupTap: model.groupTapped(id:))
            // Two independent tasks: both start when the view appears and are cancelled when it disappears.
            .task { await model.observeState() }
            .task { await model.observeEffects() }
    }
}

/// Stateless rendering — the twin of Compose `GroupsScreen`: state in, events out. Previews use it directly.
struct GroupsScreen: View {
    let state: GroupsUiState
    let toast: String?
    let onGroupTap: (String) -> Void

    var body: some View {
        // NavigationStack gives the iOS large title that collapses into the bar on scroll
        // (Compose: LargeTopAppBar + exitUntilCollapsedScrollBehavior).
        NavigationStack {
            content
                .navigationTitle("Groups")
                .background(Color.plazaBgCanvas.ignoresSafeArea())
        }
        .overlay(alignment: .bottom) {
            if let toast {
                ToastView(text: toast)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.plaza(PlazaMotion.easingStandard, duration: PlazaMotion.base), value: toast)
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

private extension String {
    /// "+₴ 230,00" / "−₴ 1 450,00" -> "₴ 230,00": VoiceOver reads "+"/"−" literally; the words carry the direction.
    var withoutSign: String {
        guard let first, first == "+" || first == "\u{2212}" else { return self }
        return String(dropFirst())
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
    GroupsScreen(state: GroupsUiState(isLoading: false, groups: previewGroups), toast: nil, onGroupTap: { _ in })
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    GroupsScreen(state: GroupsUiState(isLoading: true, groups: []), toast: nil, onGroupTap: { _ in })
}

#Preview("Empty") {
    let _ = PlazaFonts.register()
    GroupsScreen(state: GroupsUiState(isLoading: false, groups: []), toast: nil, onGroupTap: { _ in })
}
