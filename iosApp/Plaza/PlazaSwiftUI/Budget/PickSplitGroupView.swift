import PlazaDesignSystem
import Shared
import SwiftUI

typealias PickSplitGroupModel = KotlinScreenModel<
    PickSplitGroupUiState, any PickSplitGroupIntent, any PickSplitGroupEffect
>

/// The sheet with Split's groups to import from; a tap picks one — the twin of Compose `PickSplitGroupRoute`.
struct PickSplitGroupView: View {
    @State private var model: PickSplitGroupModel?

    var body: some View {
        PickSplitGroupScreen(
            state: model?.state ?? PickSplitGroupUiState(isLoading: true, groups: []),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .presentationDetents([.medium, .large])
        .task {
            let model = model ?? PickSplitGroupModel { ViewModels.shared.pickSplitGroup(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct PickSplitGroupScreen: View {
    let state: PickSplitGroupUiState
    let send: (any PickSplitGroupIntent) -> Void

    var body: some View {
        NavigationStack {
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .plazaScreen(title: Text("Import from Split"), isCompact: true)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close") { send(PickSplitGroupIntentCloseClicked.shared) }
                    }
                }
        }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading groups")
        } else if state.hasNoGroups {
            ContentUnavailableView(
                "No Split groups",
                systemImage: "person.2",
                description: Text("Create a group in Split, add expenses, and move your share here.")
            )
        } else {
            List {
                ForEach(state.groups, id: \.id) { group in
                    Button { send(PickSplitGroupIntentGroupClicked(groupId: group.id)) } label: {
                        PlazaListRow(
                            title: Text(verbatim: group.name),
                            subtitle: Text(verbatim: group.currencyCode),
                            showsDisclosure: true
                        ) {
                            TintTile(name: group.name)
                        } trailing: {
                            EmptyView()
                        }
                    }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
        }
    }
}
