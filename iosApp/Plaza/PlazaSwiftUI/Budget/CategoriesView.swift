import PlazaDesignSystem
import Shared
import SwiftUI

typealias CategoriesModel = KotlinScreenModel<CategoriesUiState, any CategoriesIntent, any CategoriesEffect>

/// Every category with its monthly limit — the twin of Compose `CategoriesRoute`.
struct CategoriesView: View {
    @State private var model: CategoriesModel?

    var body: some View {
        CategoriesScreen(
            state: model?.state ?? CategoriesUiState(isLoading: true, categories: []),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? CategoriesModel { ViewModels.shared.budgetCategories(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct CategoriesScreen: View {
    let state: CategoriesUiState
    let send: (any CategoriesIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Categories"))
            .toolbar {
                if !state.isLoading {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Add category", systemImage: "plus") { send(CategoriesIntentAddCategoryClicked.shared) }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading categories")
        } else {
            List {
                ForEach(state.categories, id: \.id) { category in
                    Button { send(CategoriesIntentCategoryClicked(categoryId: category.id)) } label: {
                        PlazaListRow(
                            title: Text(verbatim: category.label.displayName),
                            subtitle: category.monthlyLimit.map { Text("\($0) a month") } ?? Text("No monthly limit"),
                            showsDisclosure: true
                        ) {
                            ColorDot(label: category.label)
                        } trailing: {
                            EmptyView()
                        }
                    }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        CategoriesScreen(
            state: CategoriesUiState(isLoading: false, categories: [
                CategoryItem(
                    id: 1, label: CategoryLabel(presetKey: "groceries", name: "", colorIndex: 0), monthlyLimit: "₴ 6 000,00"
                ),
                CategoryItem(id: 9, label: CategoryLabel(presetKey: nil, name: "Pets", colorIndex: 2), monthlyLimit: nil),
            ]),
            send: { _ in }
        )
    }
}
