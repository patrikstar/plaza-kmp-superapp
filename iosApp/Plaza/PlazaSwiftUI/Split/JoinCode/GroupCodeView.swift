import PlazaDesignSystem
import Shared
import SwiftUI

typealias GroupCodeModel = KotlinScreenModel<GroupCodeUiState, any GroupCodeIntent, any GroupCodeEffect>

/// The QR code that lets whoever scans it join the group — the twin of Compose `GroupCodeRoute`.
struct GroupCodeView: View {
    let groupId: String
    @State private var model: GroupCodeModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        GroupCodeScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Turn off all QR codes?"),
                isPresented: overlays.presents(
                    GroupCodeDialogConfirmTurnOff.self,
                    onDismiss: { model?.dismiss($0) }
                )
            ) {
                Button("Turn off", role: .destructive) { model?.send(GroupCodeIntentTurnOffConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Nobody can join with a code of this group any more, also with one that another member has shown. You can make a new one.")
            }
            .task {
                let model = model ?? GroupCodeModel { ViewModels.shared.groupCode(store: $0, groupId: groupId) }
                self.model = model
                await model.observe()
            }
    }
}

private extension GroupCodeUiState {
    static let loading = GroupCodeUiState(isLoading: true, groupName: "", link: "", canTurnOff: false)
}

/// Stateless rendering — the twin of Compose `GroupCodeScreen`.
struct GroupCodeScreen: View {
    let state: GroupCodeUiState
    let send: (any GroupCodeIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("QR code"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Making a QR code")
        } else {
            ScrollView {
                VStack(spacing: PlazaSpacing.md) {
                    Text(verbatim: state.groupName)
                        .plazaTextStyle(.headline)
                        .foregroundStyle(Color.plazaTextPrimary)
                    QrCode(text: state.link)
                        .accessibilityElement()
                        .accessibilityAddTraits(.isImage)
                        .accessibilityLabel(Text("QR code of the group \(state.groupName)"))
                    Text("Whoever scans it in Plaza, with “Scan QR code” in Split, can join the group for the next 24 hours.")
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                    if state.canTurnOff {
                        Button("Turn off QR codes") { send(GroupCodeIntentTurnOffClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                    }
                }
                .multilineTextAlignment(.center)
                .padding(PlazaSpacing.md)
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        GroupCodeScreen(
            state: GroupCodeUiState(
                isLoading: false, groupName: "Weekend in Lviv", link: "plaza://split/join/kJ3x9fQ2LmN8vR5tYw1ZbA",
                canTurnOff: true
            ),
            send: { _ in }
        )
    }
}
