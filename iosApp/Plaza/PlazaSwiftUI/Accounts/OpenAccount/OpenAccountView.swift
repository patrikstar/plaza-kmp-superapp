import PlazaDesignSystem
import Shared
import SwiftUI

typealias OpenAccountModel = KotlinScreenModel<OpenAccountUiState, any OpenAccountIntent, any OpenAccountEffect>

/// The "New account" sheet (ADR-036) — the twin of Compose `OpenAccountRoute`.
struct OpenAccountView: View {
    @State private var model: OpenAccountModel?

    var body: some View {
        OpenAccountScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? OpenAccountModel { ViewModels.shared.openAccount(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension OpenAccountUiState {
    static let initial = OpenAccountUiState(
        isSavings: false, name: "", isNameTooLong: false, maxNameLength: 40, currencies: [], currencyCode: "", isCurrencyTaken: false,
        rate: nil
    )
}

struct OpenAccountScreen: View {
    let state: OpenAccountUiState
    let send: (any OpenAccountIntent) -> Void

    @State private var name = ""
    @FocusState private var isNameFocused: Bool

    var body: some View {
        SheetScreen(
            title: Text("New account"),
            confirm: Text("Open"),
            canConfirm: state.canOpen,
            onCancel: { send(OpenAccountIntentCloseClicked.shared) },
            onConfirm: { send(OpenAccountIntentOpenClicked.shared) }
        ) {
            Form {
                Section {
                    TextField(
                        String(localized: "account.name", defaultValue: "Name"),
                        text: $name.onSet { send(OpenAccountIntentNameChanged(name: $0)) }
                    )
                        .textInputAutocapitalization(.sentences)
                        .submitLabel(.done)
                        .focused($isNameFocused)
                } footer: {
                    if state.isNameTooLong {
                        FieldErrorText(String(localized: "At most \(Int(state.maxNameLength)) characters"))
                    }
                }
                .plazaRowBackground()
                Section {
                    Picker("Currency", selection: Binding(
                        get: { state.currencyCode },
                        set: { send(OpenAccountIntentCurrencySelected(currencyCode: $0)) }
                    )) {
                        ForEach(state.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
                    }
                } footer: {
                    if state.isCurrencyTaken {
                        FieldErrorText(String(localized: "You already have an account in this currency."))
                    }
                }
                .plazaRowBackground()
            }
        }
        .onAppear { isNameFocused = true }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    OpenAccountScreen(
        state: OpenAccountUiState(
            isSavings: false, name: "", isNameTooLong: false, maxNameLength: 40, currencies: ["UAH", "EUR"], currencyCode: "UAH",
            isCurrencyTaken: true, rate: nil
        ),
        send: { _ in }
    )
}
