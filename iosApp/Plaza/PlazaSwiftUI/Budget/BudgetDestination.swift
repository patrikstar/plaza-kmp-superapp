import Shared
import SwiftUI

/// Budget's `Route → View` mapping, exhaustive like `SplitDestination`.
struct BudgetDestination: View {
    let route: any BudgetRoute

    var body: some View {
        switch onEnum(of: route) {
        case .month:
            MonthView()
        case .expenseForm(let form):
            BudgetExpenseFormView(route: form)
        case .categories:
            CategoriesView()
        case .categoryForm(let form):
            CategoryFormView(route: form)
        case .pickSplitGroup:
            PickSplitGroupView()
        case .importFromSplit(let importFromSplit):
            ImportFromSplitView(groupId: importFromSplit.groupId)
        case .importFromBank:
            ImportFromBankView()
        }
    }
}
