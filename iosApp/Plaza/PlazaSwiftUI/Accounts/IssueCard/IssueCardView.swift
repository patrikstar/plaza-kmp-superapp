import PlazaDesignSystem
import Shared
import SwiftUI

typealias IssueCardModel = KotlinScreenModel<IssueCardUiState, any IssueCardIntent, any IssueCardEffect>

/// The "New card" sheet (ADR-041 Amendment 4) — the twin of Compose `IssueCardRoute`.
struct IssueCardView: View {
    @State private var model: IssueCardModel?

    var body: some View {
        IssueCardScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? IssueCardModel { ViewModels.shared.issueCard(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension IssueCardUiState {
    static let initial = IssueCardUiState(
        accounts: [], accountId: nil, networks: [], networkKey: "", name: "", isNameTooLong: false, maxNameLength: 40
    )
}

struct IssueCardScreen: View {
    let state: IssueCardUiState
    let send: (any IssueCardIntent) -> Void

    @State private var name = ""

    var body: some View {
        SheetScreen(
            title: Text("New card"),
            confirm: Text("Issue"),
            canConfirm: state.canIssue,
            onCancel: { send(IssueCardIntentCloseClicked.shared) },
            onConfirm: { send(IssueCardIntentIssueClicked.shared) }
        ) {
            Form {
                Section("Pays from") {
                    Picker("Pays from", selection: Binding(
                        get: { state.accountId },
                        set: { if let id = $0 { send(IssueCardIntentAccountSelected(accountId: id)) } }
                    )) {
                        ForEach(state.accounts, id: \.id) { account in
                            Text(verbatim: "\(account.name) · \(account.currencyCode)").tag(String?.some(account.id))
                        }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
                .plazaRowBackground()
                Section("Card") {
                    Picker("Card", selection: Binding(
                        get: { state.networkKey },
                        set: { send(IssueCardIntentNetworkSelected(networkKey: $0)) }
                    )) {
                        ForEach(state.networks, id: \.self) { Text(verbatim: networkName($0)).tag($0) }
                    }
                    .pickerStyle(.segmented)
                }
                .plazaRowBackground()
                Section {
                    TextField("Name (optional)", text: $name.onSet { send(IssueCardIntentNameChanged(name: $0)) })
                        .textInputAutocapitalization(.sentences)
                        .submitLabel(.done)
                } footer: {
                    if state.isNameTooLong {
                        FieldErrorText(String(localized: "At most \(Int(state.maxNameLength)) characters"))
                    } else {
                        Text("A virtual card: it works right away. A name helps you tell your cards apart.")
                    }
                }
                .plazaRowBackground()
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    IssueCardScreen(
        state: IssueCardUiState(
            accounts: [
                CardAccountUi(id: "a", name: "Currency account", currencyCode: "EUR"),
                CardAccountUi(id: "b", name: "Regular account", currencyCode: "UAH"),
            ],
            accountId: "a", networks: ["visa", "mastercard"], networkKey: "visa", name: "", isNameTooLong: false,
            maxNameLength: 40
        ),
        send: { _ in }
    )
}
