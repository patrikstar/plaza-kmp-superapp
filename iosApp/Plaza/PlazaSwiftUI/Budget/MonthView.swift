import PlazaDesignSystem
import Shared
import SwiftUI

typealias MonthModel = KotlinScreenModel<MonthUiState, any MonthIntent, any MonthEffect>

/// Budget's start screen: one month's spending (ADR-026) — the twin of Compose `MonthRoute`.
struct MonthView: View {
    @State private var model: MonthModel?

    var body: some View {
        MonthScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? MonthModel { ViewModels.shared.budgetMonth(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension MonthUiState {
    static let loading = MonthUiState(
        isLoading: true, year: 0, month: 0, canGoForward: false, totalSpent: "", totalLimit: nil,
        isOverTotalLimit: false, slices: [], categories: [], expenses: []
    )
}

struct MonthScreen: View {
    let state: MonthUiState
    let send: (any MonthIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Budget"))
            .toolbar {
                if !state.isLoading {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Add expense", systemImage: "plus") { send(MonthIntentAddExpenseClicked.shared) }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the budget")
        } else {
            List {
                Section {
                    VStack(spacing: PlazaSpacing.md) {
                        monthSwitcher
                        chart
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, PlazaSpacing.xs)
                }
                .plazaRowBackground()
                if !state.categories.isEmpty {
                    Section("Categories") {
                        ForEach(state.categories, id: \.id) { SpendingRow(row: $0) }
                    }
                    .plazaRowBackground()
                }
                expenses
                actions
            }
            .plazaListStyle()
        }
    }

    private var monthTitle: String {
        Date.local(year: state.year, month: state.month, day: 1).formatted(.dateTime.month(.wide).year())
    }

    // Borderless: otherwise a tap anywhere in the row of the list would press both arrows.
    private var monthSwitcher: some View {
        HStack {
            Button("Previous month", systemImage: "chevron.left") { send(MonthIntentPreviousMonthClicked.shared) }
                .frame(minWidth: 44, minHeight: 44)
            Text(verbatim: monthTitle)
                .plazaTextStyle(.title)
                .foregroundStyle(Color.plazaTextPrimary)
                .frame(maxWidth: .infinity)
                .accessibilityAddTraits(.isHeader)
            Button("Next month", systemImage: "chevron.right") { send(MonthIntentNextMonthClicked.shared) }
                .frame(minWidth: 44, minHeight: 44)
                .disabled(!state.canGoForward)
        }
        .labelStyle(.iconOnly)
        .buttonStyle(.borderless)
    }

    private var chart: some View {
        DonutChart(slices: state.slices, accessibilityText: chartText) {
            VStack(spacing: 0) {
                (state.slices.isEmpty ? Text("No spending") : Text("Spent"))
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
                AmountText(
                    state.totalSpent,
                    direction: state.isOverTotalLimit ? .negative : .neutral,
                    accessibilityLabel: state.totalSpent
                )
                if let limit = state.totalLimit {
                    Text("of \(limit)")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            }
        }
    }

    private var chartText: String {
        if let limit = state.totalLimit {
            String(localized: "Spent \(state.totalSpent) of \(limit)")
        } else {
            String(localized: "Spent \(state.totalSpent) in \(monthTitle)")
        }
    }

    private var expenses: some View {
        Section("Expenses") {
            if state.hasNoExpenses {
                VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                    Text("No expenses this month")
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaTextPrimary)
                    Text("Add one yourself, or move it here from Split or Banking.")
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            }
            ForEach(state.expenses, id: \.id) { expense in
                Button { send(MonthIntentExpenseClicked(expenseId: expense.id)) } label: { row(for: expense) }
                    .accessibilityHint(Text("Edit expense"))
            }
        }
        .plazaRowBackground()
    }

    private func row(for expense: ExpenseRow) -> some View {
        let day = Date.local(year: state.year, month: state.month, day: expense.day)
        let details = [
            expense.category.displayName,
            day.formatted(.dateTime.day().month(.abbreviated)),
            expense.isFromSplit ? String(localized: "From Split") : nil,
            expense.isFromBank ? String(localized: "From a card") : nil,
        ]
        return PlazaListRow(
            title: Text(verbatim: expense.title),
            subtitle: Text(verbatim: details.compactMap(\.self).joined(separator: " · "))
        ) {
            TintTile(name: expense.title)
        } trailing: {
            AmountText(expense.amount, direction: .neutral, accessibilityLabel: expense.amount)
        }
        .accessibilityElement(children: .combine)
    }

    private var actions: some View {
        Section {
            action("Categories", systemImage: "square.grid.2x2", MonthIntentCategoriesClicked.shared)
            action("Import from Split", systemImage: "person.2", MonthIntentImportFromSplitClicked.shared)
            action("Import card payments", systemImage: "creditcard", MonthIntentImportFromBankClicked.shared)
        }
        .plazaRowBackground()
    }

    private func action(_ title: LocalizedStringKey, systemImage: String, _ intent: any MonthIntent) -> some View {
        Button { send(intent) } label: {
            HStack {
                Label(title, systemImage: systemImage)
                    .foregroundStyle(Color.plazaTextPrimary)
                Spacer()
                DisclosureChevron()
            }
            .contentShape(Rectangle())
        }
    }
}

/// What a category spent, of its limit if it has one. VoiceOver: "Groceries, ₴ 800,00 of ₴ 1 000,00, ₴ 200,00 left".
private struct SpendingRow: View {
    let row: CategoryRow

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            HStack(spacing: PlazaSpacing.sm) {
                ColorDot(label: row.label)
                Text(verbatim: row.label.displayName)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                Spacer()
                Text(verbatim: amounts)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            if let progress = row.progress {
                ProgressView(value: Double(progress.floatValue))
                    .tint(row.isOverLimit ? Color.plazaAmountNegative : row.label.color)
            }
            if let remaining {
                Text(verbatim: remaining)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(row.isOverLimit ? Color.plazaAmountNegative : Color.plazaTextSecondary)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: [row.label.displayName, amounts, remaining].compactMap(\.self).joined(separator: ", ")))
    }

    private var amounts: String {
        row.limit.map { String(localized: "\(row.spent) of \($0)") } ?? row.spent
    }

    private var remaining: String? {
        row.remaining.map { row.isOverLimit ? String(localized: "\($0) over") : String(localized: "\($0) left") }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let groceries = CategoryLabel(presetKey: "groceries", name: "Groceries", colorIndex: 0)
    let dining = CategoryLabel(presetKey: "dining", name: "Dining out", colorIndex: 1)
    NavigationStack {
        MonthScreen(
            state: MonthUiState(
                isLoading: false, year: 2026, month: 12, canGoForward: false, totalSpent: "₴ 9 650,00",
                totalLimit: "₴ 12 000,00", isOverTotalLimit: false,
                slices: [DonutSlice(colorIndex: 0, fraction: 0.65), DonutSlice(colorIndex: 1, fraction: 0.35)],
                categories: [
                    CategoryRow(
                        id: 1, label: groceries, spent: "₴ 5 300,00", limit: "₴ 6 000,00", remaining: "₴ 700,00",
                        progress: 0.88, isOverLimit: false
                    ),
                    CategoryRow(
                        id: 2, label: dining, spent: "₴ 2 900,00", limit: "₴ 2 000,00", remaining: "₴ 900,00",
                        progress: 1, isOverLimit: true
                    ),
                ],
                expenses: [
                    ExpenseRow(
                        id: 1, title: "Silpo", amount: "₴ 1 240,00", category: groceries, day: 18, isFromSplit: false,
                        isFromBank: true
                    ),
                ]
            ),
            send: { _ in }
        )
    }
}
