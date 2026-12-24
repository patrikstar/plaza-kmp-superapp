import PlazaDesignSystem
import Shared
import SwiftUI

typealias BasePickerModel = KotlinScreenModel<BasePickerUiState, any BasePickerIntent, any BasePickerEffect>

/// The "Base currency" sheet — the twin of Compose `BasePickerRoute`.
struct BasePickerView: View {
    @State private var model: BasePickerModel?

    var body: some View {
        BasePickerScreen(
            state: model?.state ?? BasePickerUiState(codes: [], selectedCode: ""),
            send: { model?.send($0) }
        )
        .task {
            let model = model ?? BasePickerModel { ViewModels.shared.ratesBasePicker(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct BasePickerScreen: View {
    let state: BasePickerUiState
    let send: (any BasePickerIntent) -> Void

    var body: some View {
        SheetScreen(
            title: Text("Base currency"),
            confirm: Text("Done"),
            onCancel: { send(BasePickerIntentCloseClicked.shared) },
            onConfirm: { send(BasePickerIntentDoneClicked.shared) }
        ) {
            Form {
                Picker("Base currency", selection: Binding(
                    get: { state.selectedCode },
                    set: { send(BasePickerIntentCurrencyClicked(code: $0)) }
                )) {
                    ForEach(state.codes, id: \.self) { Text(verbatim: $0).tag($0) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
                .plazaRowBackground()
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    BasePickerScreen(state: BasePickerUiState(codes: ["EUR", "UAH", "USD"], selectedCode: "EUR"), send: { _ in })
}
