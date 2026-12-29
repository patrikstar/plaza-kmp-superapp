import PlazaDesignSystem
import Shared
import SwiftUI

typealias KycStatusModel = KotlinScreenModel<KycStatusUiState, any KycStatusIntent, any KycStatusEffect>

/// How far my application is (ADR-037) — the twin of Compose `KycStatusRoute`.
struct KycStatusView: View {
    @State private var model: KycStatusModel?

    var body: some View {
        KycStatusScreen(
            state: model?.state ?? KycStatusUiState(status: nil, fullName: "", documentEnding: ""),
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? KycStatusModel { ViewModels.shared.kycStatus(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct KycStatusScreen: View {
    let state: KycStatusUiState
    var refresh: PullToRefresh?
    let send: (any KycStatusIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Identity check"))
    }

    @ViewBuilder
    private var content: some View {
        switch state.status {
        case nil:
            ProgressView("Loading your application")
        case .notStarted:
            message(
                "Open your first account",
                Text("The bank first has to know who you are. You will need your details, an address, and a document to photograph. It takes about three minutes.")
                    + Text(verbatim: "\n\n") + KycText.sandboxNote,
                systemImage: "person.text.rectangle",
                action: "Start", KycStatusIntentFillInClicked.shared
            )
        case .started:
            message(
                "Your application isn’t finished",
                Text("What you have filled in is saved. Continue where you stopped."),
                systemImage: "square.and.pencil",
                action: "Continue", KycStatusIntentFillInClicked.shared
            )
        case .inReview:
            message(
                "We are checking your details",
                Text("It usually takes a few seconds. The answer will show up here."),
                systemImage: "hourglass"
            )
        case .approved:
            message(
                "Your identity is confirmed",
                Text("\(state.fullName), document •••• \(state.documentEnding). Your first account is open."),
                systemImage: "checkmark.seal",
                action: "Go to Banking", KycStatusIntentOpenBankClicked.shared
            )
        case .rejected:
            message(
                "We couldn’t confirm your document",
                Text("Check your details and send them again. We have erased your tax number, document number and photos, so please add them once more."),
                systemImage: "exclamationmark.triangle",
                action: "Correct and send again", KycStatusIntentFillInClicked.shared
            )
        }
    }

    private func message(
        _ title: LocalizedStringKey,
        _ description: Text,
        systemImage: String,
        action: LocalizedStringKey? = nil,
        _ intent: (any KycStatusIntent)? = nil
    ) -> some View {
        ContentUnavailableView {
            Label(title, systemImage: systemImage)
        } description: {
            description
        } actions: {
            if let action, let intent {
                Button(action) { send(intent) }
                    .buttonStyle(PlazaButtonStyle(.primary))
            }
        }
        .plazaPullable()
        .plazaRefreshable(refresh)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        KycStatusScreen(
            state: KycStatusUiState(status: .notStarted, fullName: "", documentEnding: ""),
            send: { _ in }
        )
    }
}
