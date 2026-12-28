import PlazaDesignSystem
import Shared
import SwiftUI

typealias ImportFromSplitModel = KotlinScreenModel<
    ImportFromSplitUiState, any ImportFromSplitIntent, any ImportFromSplitEffect
>

/// My shares of a Split group's expenses, to move into the budget (ADR-026) — the twin of Compose `ImportFromSplitRoute`.
struct ImportFromSplitView: View {
    let groupId: String
    @State private var model: ImportFromSplitModel?
    @State private var toast: String?

    var body: some View {
        ImportFromSplitScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaToast($toast)
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? ImportFromSplitModel { ViewModels.shared.importFromSplit(store: $0, groupId: groupId) }
                self.model = model
                await model.observe()
            }
            .task(id: model == nil) {
                guard let model else { return }
                for await effect in model.effects {
                    switch onEnum(of: effect) {
                    case .imported(let imported): toast = importedText(count: imported.count)
                    }
                }
            }
    }
}

private extension ImportFromSplitUiState {
    static let loading = ImportFromSplitUiState(
        isLoading: true, groupName: "", groupCurrencyCode: "", budgetCurrencyCode: "", items: [], categories: [],
        selectedCategoryId: nil
    )
}

struct ImportFromSplitScreen: View {
    let state: ImportFromSplitUiState
    let send: (any ImportFromSplitIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: state.groupName.isEmpty ? Text("Move to Budget") : Text(verbatim: state.groupName))
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the group’s expenses")
        } else if state.items.isEmpty {
            ContentUnavailableView(
                "Nothing to move",
                systemImage: "chart.pie",
                description: Text("You have no unimported shares in this group.")
            )
        } else {
            List {
                Section {
                    CategoryPicker(
                        title: "Put into category", categories: state.categories,
                        selectedId: state.selectedCategoryId?.int64Value
                    ) { send(ImportFromSplitIntentCategorySelected(categoryId: $0)) }
                } footer: {
                    if state.needsConversion {
                        Text("Shares in \(state.groupCurrencyCode) are converted to \(state.budgetCurrencyCode) at today’s rate.")
                    }
                }
                .plazaRowBackground()
                Section {
                    ForEach(state.items, id: \.expenseId) { item in
                        ImportRow(
                            title: item.title, subtitle: nil, amount: item.myShare, isSelected: item.isSelected,
                            isImported: item.isImported,
                            note: item.isPaymentImported ? Text("The whole payment is already in the budget") : nil
                        ) { send(ImportFromSplitIntentItemToggled(expenseId: item.expenseId)) }
                    }
                } header: {
                    Text("Your shares")
                } footer: {
                    if state.hasNothingToImport { Text("You have no unimported shares in this group.") }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .safeAreaInset(edge: .bottom) {
                if state.canImport {
                    ImportButton(count: state.selectedCount) { send(ImportFromSplitIntentImportClicked.shared) }
                }
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ImportFromSplitScreen(
            state: ImportFromSplitUiState(
                isLoading: false, groupName: "Berlin", groupCurrencyCode: "EUR", budgetCurrencyCode: "UAH",
                items: [
                    ImportItem(
                        expenseId: "1", title: "Hotel", myShare: "€ 160,00",
                        isImported: false, isSelected: true, isPaymentImported: false
                    ),
                    ImportItem(
                        expenseId: "2", title: "Museum", myShare: "€ 12,00",
                        isImported: true, isSelected: true, isPaymentImported: false
                    ),
                ],
                categories: [
                    CategoryOption(id: 8, label: CategoryLabel(presetKey: "other", name: "Other", colorIndex: 7)),
                ],
                selectedCategoryId: 8
            ),
            send: { _ in }
        )
    }
}
