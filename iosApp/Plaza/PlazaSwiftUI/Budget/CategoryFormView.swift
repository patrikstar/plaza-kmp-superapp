import PlazaDesignSystem
import Shared
import SwiftUI

typealias CategoryFormModel = KotlinScreenModel<CategoryFormUiState, any CategoryFormIntent, any CategoryFormEffect>

/// The sheet for a new category and for changing one — the twin of Compose `CategoryFormRoute`.
struct CategoryFormView: View {
    let route: any BudgetRouteCategoryForm
    @State private var model: CategoryFormModel?

    var body: some View {
        CategoryFormScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .presentationDetents([.medium, .large])
            .task {
                let model = model ?? CategoryFormModel { ViewModels.shared.budgetCategoryForm(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension CategoryFormUiState {
    static let loading = CategoryFormUiState(
        isLoading: true, isEditing: false, presetKey: nil, name: "", nameError: nil, nameMaxLength: 40, limit: "",
        limitError: nil, currencyCode: "", canSave: false
    )
}

struct CategoryFormScreen: View {
    let state: CategoryFormUiState
    let send: (any CategoryFormIntent) -> Void

    var body: some View {
        SheetScreen(
            title: state.isEditing ? Text("Edit category") : Text("New category"),
            confirm: Text("Save"),
            canConfirm: state.canSave,
            onCancel: { send(CategoryFormIntentCloseClicked.shared) },
            onConfirm: { send(CategoryFormIntentSaveClicked.shared) }
        ) {
            if state.isLoading {
                ProgressView("Loading the category").frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                CategoryFields(state: state, send: send)
            }
        }
    }
}

/// Created when the content is there, so the local texts start with the category being changed.
private struct CategoryFields: View {
    let state: CategoryFormUiState
    let send: (any CategoryFormIntent) -> Void

    @State private var name: String
    @State private var limit: String
    @FocusState private var isNameFocused: Bool

    init(state: CategoryFormUiState, send: @escaping (any CategoryFormIntent) -> Void) {
        self.state = state
        self.send = send
        _name = State(initialValue: state.name)
        _limit = State(initialValue: state.limit)
    }

    var body: some View {
        Form {
            Section {
                if state.canRename {
                    TextField(
                        String(localized: "category.name", defaultValue: "Name"),
                        text: $name.onSet { send(CategoryFormIntentNameChanged(name: $0)) }
                    )
                        .textInputAutocapitalization(.sentences)
                        .focused($isNameFocused)
                } else {
                    Text(verbatim: CategoryLabel(presetKey: state.presetKey, name: state.name, colorIndex: 0).displayName)
                        .foregroundStyle(Color.plazaTextPrimary)
                }
            } footer: {
                if let error = state.nameError {
                    FieldErrorText(error.message(maxLength: state.nameMaxLength))
                } else if !state.canRename {
                    Text("Built-in categories keep their name.")
                }
            }
            .plazaRowBackground()
            Section {
                AmountField(
                    title: "Monthly limit",
                    text: $limit.onSet { send(CategoryFormIntentLimitChanged(limit: $0)) },
                    currencyCode: state.currencyCode
                )
            } footer: {
                if let error = state.limitError {
                    FieldErrorText(error.message)
                } else {
                    Text("Leave empty for no limit.")
                }
            }
            .plazaRowBackground()
        }
        .onAppear { if !state.isEditing { isNameFocused = true } }
    }
}
