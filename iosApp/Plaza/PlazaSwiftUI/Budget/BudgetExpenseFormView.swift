import PlazaDesignSystem
import Shared
import SwiftUI

typealias BudgetExpenseFormModel = KotlinScreenModel<
    BudgetExpenseFormUiState, any BudgetExpenseFormIntent, any BudgetExpenseFormEffect
>

/// The sheet for a new expense of the budget and for changing one — the twin of Budget's Compose `ExpenseFormRoute`.
struct BudgetExpenseFormView: View {
    let route: any BudgetRouteExpenseForm
    @State private var model: BudgetExpenseFormModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        BudgetExpenseFormScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Delete this expense?"),
                isPresented: overlays.presents(
                    BudgetExpenseFormDialogConfirmDelete.self,
                    onDismiss: { model?.dismiss($0) }
                )
            ) {
                Button("Delete", role: .destructive) { model?.send(BudgetExpenseFormIntentDeleteConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("It disappears from the budget. This can’t be undone.")
            }
            .task {
                let model = model ?? BudgetExpenseFormModel {
                    ViewModels.shared.budgetExpenseForm(store: $0, route: route)
                }
                self.model = model
                await model.observe()
            }
    }
}

private extension BudgetExpenseFormUiState {
    static let loading = BudgetExpenseFormUiState(
        isLoading: true, isEditing: false, title: "", titleError: nil, titleMaxLength: 40, amount: "", amountError: nil,
        currencyCode: "", categories: [], selectedCategoryId: nil, year: 0, month: 0, day: 0, canSave: false
    )
}

struct BudgetExpenseFormScreen: View {
    let state: BudgetExpenseFormUiState
    let send: (any BudgetExpenseFormIntent) -> Void

    var body: some View {
        SheetScreen(
            title: state.isEditing ? Text("Edit expense") : Text("New expense"),
            confirm: Text("Save"),
            canConfirm: state.canSave,
            onCancel: { send(BudgetExpenseFormIntentCloseClicked.shared) },
            onConfirm: { send(BudgetExpenseFormIntentSaveClicked.shared) }
        ) {
            if state.isLoading {
                ProgressView("Loading the expense").frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                BudgetExpenseFields(state: state, send: send)
            }
        }
    }
}

/// Created when the content is there, so the local texts start with the expense being changed.
private struct BudgetExpenseFields: View {
    let state: BudgetExpenseFormUiState
    let send: (any BudgetExpenseFormIntent) -> Void

    @State private var title: String
    @State private var amount: String
    @FocusState private var focusedField: Field?

    private enum Field { case title, amount }

    init(state: BudgetExpenseFormUiState, send: @escaping (any BudgetExpenseFormIntent) -> Void) {
        self.state = state
        self.send = send
        _title = State(initialValue: state.title)
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        Form {
            Section {
                TextField("What for", text: $title.onSet { send(BudgetExpenseFormIntentTitleChanged(title: $0)) })
                    .textInputAutocapitalization(.sentences)
                    .submitLabel(.next)
                    .focused($focusedField, equals: .title)
                    .onSubmit { focusedField = .amount }
            } footer: {
                if let error = state.titleError { FieldErrorText(error.message(maxLength: state.titleMaxLength)) }
            }
            .plazaRowBackground()
            Section {
                AmountField(
                    title: "Amount",
                    text: $amount.onSet { send(BudgetExpenseFormIntentAmountChanged(amount: $0)) },
                    currencyCode: state.currencyCode
                )
                    .focused($focusedField, equals: .amount)
            } footer: {
                if let error = state.amountError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            Section {
                CategoryPicker(
                    title: "Category", categories: state.categories, selectedId: state.selectedCategoryId?.int64Value
                ) { send(BudgetExpenseFormIntentCategorySelected(categoryId: $0)) }
            } footer: {
                Text("Date: \(date)")
            }
            .plazaRowBackground()
            if state.isEditing {
                Section {
                    Button(role: .destructive) { send(BudgetExpenseFormIntentDeleteClicked.shared) } label: {
                        Text("Delete expense").frame(maxWidth: .infinity)
                    }
                }
                .plazaRowBackground()
            }
        }
        .onAppear { if !state.isEditing { focusedField = .title } }
    }

    private var date: String {
        Date.local(year: state.year, month: state.month, day: state.day).formatted(date: .long, time: .omitted)
    }
}
