import PlazaDesignSystem
import Shared
import SwiftUI

typealias ChooseGroupModel = KotlinScreenModel<ChooseGroupUiState, any ChooseGroupIntent, any ChooseGroupEffect>

/// The sheet with the groups a payment of the bank can become an expense of; a tap picks one (ADR-054) — the twin of Compose
/// `ChooseGroupRoute`.
struct ChooseGroupView: View {
    let route: SplitRouteChooseGroup
    @State private var model: ChooseGroupModel?

    var body: some View {
        ChooseGroupScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .presentationDetents([.medium, .large])
            .task {
                let model = model ?? ChooseGroupModel { ViewModels.shared.chooseGroup(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension ChooseGroupUiState {
    static let loading = ChooseGroupUiState(isLoading: true, paymentTitle: "", paymentAmount: "", groups: [])
}

struct ChooseGroupScreen: View {
    let state: ChooseGroupUiState
    let send: (any ChooseGroupIntent) -> Void

    var body: some View {
        SheetScreen(title: Text("Split with a group"), onCancel: { send(ChooseGroupIntentCloseClicked.shared) }) {
            if state.isLoading {
                ProgressView("Loading groups").frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                List {
                    Section {
                        ValueRow(title: Text(verbatim: state.paymentTitle), value: state.paymentAmount)
                    }
                    .plazaRowBackground()
                    groups
                    Section {
                        Button("New group") { send(ChooseGroupIntentCreateGroupClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                            .plazaButtonRow()
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var groups: some View {
        if state.hasNoGroups {
            ContentUnavailableView(
                "No groups yet",
                systemImage: "person.3",
                description: Text("Create a group, and this payment becomes its first expense.")
            )
            .plazaButtonRow()
        } else {
            Section {
                ForEach(state.groups, id: \.id) { group in
                    Button { send(ChooseGroupIntentGroupClicked(groupId: group.id)) } label: {
                        PlazaListRow(
                            title: Text(verbatim: group.name),
                            subtitle: Text("\(Int(group.memberCount)) members"),
                            showsDisclosure: true
                        ) {
                            TintTile(name: group.name)
                        } trailing: {
                            EmptyView()
                        }
                    }
                }
            }
            .plazaRowBackground()
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    ChooseGroupScreen(
        state: ChooseGroupUiState(
            isLoading: false, paymentTitle: "Corner Bistro", paymentAmount: "€ 32,50",
            groups: [ChooseGroupItem(id: "1", name: "Weekend in Lviv", memberCount: 4)]
        ),
        send: { _ in }
    )
}
