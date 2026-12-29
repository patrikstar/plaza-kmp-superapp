import PlazaDesignSystem
import Shared
import SwiftUI

typealias OpenAccountModel = KotlinScreenModel<OpenAccountUiState, any OpenAccountIntent, any OpenAccountEffect>

/// The "New account" sheet (ADR-036), also for savings (ADR-055) — the twin of Compose `OpenAccountRoute`.
struct OpenAccountView: View {
    let kind: AccountKind
    @State private var model: OpenAccountModel?

    var body: some View {
        OpenAccountScreen(state: model?.state ?? .initial(kind), send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? OpenAccountModel { ViewModels.shared.openAccount(store: $0, kind: kind) }
                self.model = model
                await model.observe()
            }
    }
}

private extension OpenAccountUiState {
    static func initial(_ kind: AccountKind) -> OpenAccountUiState {
        OpenAccountUiState(
            isSavings: kind == .savings, name: "", isNameTooLong: false, maxNameLength: 40, currencies: [],
            currencyCode: "", isCurrencyTaken: false, rate: nil
        )
    }
}

struct OpenAccountScreen: View {
    let state: OpenAccountUiState
    let send: (any OpenAccountIntent) -> Void

    @State private var name: String
    @FocusState private var isNameFocused: Bool

    init(state: OpenAccountUiState, send: @escaping (any OpenAccountIntent) -> Void) {
        self.state = state
        self.send = send
        // Most people keep the suggested name.
        _name = State(initialValue: state.isSavings ? String(localized: "Savings") : "")
    }

    var body: some View {
        SheetScreen(
            title: state.isSavings ? Text("New savings account") : Text("New account"),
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
                    VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                        if let rate = state.rate {
                            Text("\(rate) a year. Interest comes on the 1st of every month, and the money stays available at any time.")
                        }
                        if state.isCurrencyTaken {
                            FieldErrorText(
                                state.isSavings
                                    ? String(localized: "You already have savings in this currency.")
                                    : String(localized: "You already have an account in this currency.")
                            )
                        }
                    }
                }
                .plazaRowBackground()
            }
        }
        .onAppear { isNameFocused = !state.isSavings }
        // Also what was suggested. The first state comes before the ViewModel.
        .onChange(of: state.currencies, initial: true) {
            if name != state.name { send(OpenAccountIntentNameChanged(name: name)) }
        }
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
