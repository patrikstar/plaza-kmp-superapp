import PlazaDesignSystem
import Shared
import SwiftUI

typealias JoinGroupModel = KotlinScreenModel<JoinGroupUiState, any JoinGroupIntent, any JoinGroupEffect>

/// The group that a scanned code leads to — the twin of Compose `JoinGroupRoute`.
struct JoinGroupView: View {
    let code: String
    @State private var model: JoinGroupModel?

    var body: some View {
        JoinGroupScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? JoinGroupModel { ViewModels.shared.joinGroup(store: $0, code: code) }
                self.model = model
                await model.observe()
            }
    }
}

private extension JoinGroupUiState {
    static let loading = JoinGroupUiState(
        isLoading: true, hasEnded: false, groupName: "", invitedBy: "", memberCount: 0, names: [], choice: nil, isNameTaken: false
    )
}

/// Stateless rendering — the twin of Compose `JoinGroupScreen`.
struct JoinGroupScreen: View {
    let state: JoinGroupUiState
    let send: (any JoinGroupIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Join a group"), isCompact: true)
            .plazaBottomActions(isVisible: !state.isLoading && !state.hasEnded) {
                Button("Join") { send(JoinGroupIntentJoinClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canJoin)
            }
            .onChange(of: state.isNameTaken) { _, isNameTaken in
                if isNameTaken { AccessibilityNotification.Announcement(nameTaken).post() }
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Looking for the group")
        } else if state.hasEnded {
            ContentUnavailableView(
                "This QR code no longer works",
                systemImage: "qrcode",
                description: Text("It has expired or was turned off. Ask for a new one.")
            )
        } else {
            offer
        }
    }

    private var offer: some View {
        List {
            Section {
                InvitationSummary(
                    invitedBy: state.invitedBy, groupName: state.groupName, memberCount: Int(state.memberCount)
                )
            }
            .plazaRowBackground()
            if !state.names.isEmpty {
                Section {
                    ForEach(state.names, id: \.memberId) { name in
                        choice(Text(verbatim: name.name), WhoAmIName(memberId: name.memberId))
                    }
                    choice(Text("I’m new here"), WhoAmINewHere.shared)
                } header: {
                    Text("Which one is you?").textCase(nil)
                } footer: {
                    if state.isNameTaken { FieldErrorText(nameTaken) }
                }
                .plazaRowBackground()
            }
        }
        .plazaListStyle()
    }

    private func choice(_ title: Text, _ choice: any WhoAmI) -> some View {
        ChoiceRow(title: title, isSelected: (state.choice as? NSObject)?.isEqual(choice) ?? false) {
            send(JoinGroupIntentChosen(choice: choice))
        }
    }

    private var nameTaken: String { String(localized: "Somebody else has just taken this name. Choose again.") }
}

#Preview("Offer") {
    let _ = PlazaFonts.register()
    NavigationStack {
        JoinGroupScreen(
            state: JoinGroupUiState(
                isLoading: false, hasEnded: false, groupName: "Ski trip to Bukovel", invitedBy: "Andrii", memberCount: 4,
                names: [FreeNameItem(memberId: "1", name: "Sofiia"), FreeNameItem(memberId: "2", name: "Maksym")],
                choice: WhoAmIName(memberId: "2"), isNameTaken: false
            ),
            send: { _ in }
        )
    }
}

#Preview("Ended") {
    let _ = PlazaFonts.register()
    NavigationStack {
        JoinGroupScreen(
            state: JoinGroupUiState(
                isLoading: false, hasEnded: true, groupName: "", invitedBy: "", memberCount: 0, names: [], choice: nil,
                isNameTaken: false
            ),
            send: { _ in }
        )
    }
}
