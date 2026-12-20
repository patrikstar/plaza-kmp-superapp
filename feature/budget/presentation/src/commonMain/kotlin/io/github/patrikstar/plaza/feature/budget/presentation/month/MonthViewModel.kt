package io.github.patrikstar.plaza.feature.budget.presentation.month

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategorySpending
import io.github.patrikstar.plaza.feature.budget.domain.MonthSummary
import io.github.patrikstar.plaza.feature.budget.domain.Today
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.toLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.minusMonth
import kotlinx.datetime.number
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

/** One month's spending against the limits (ADR-026); starts on the current month. */
@OptIn(ExperimentalCoroutinesApi::class)
public class MonthViewModel internal constructor(
    private val repository: BudgetRepository,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<MonthUiState, MonthIntent, MonthEffect>(MonthUiState()) {

    private val shownMonth = MutableStateFlow(today().yearMonth)

    init {
        shownMonth
            .onEach { month -> reduce { copy(year = month.year, month = month.month.number) } }
            .flatMapLatest { month -> repository.observeMonth(month) }
            .observeScreenContent(onBack = { navigator.back() }, onValue = { reduce { it.toState() } })
    }

    override fun onIntent(intent: MonthIntent) {
        when (intent) {
            MonthIntent.PreviousMonthClicked -> shownMonth.value = shownMonth.value.minusMonth()
            MonthIntent.NextMonthClicked -> if (shownMonth.value < today().yearMonth) {
                shownMonth.value = shownMonth.value.plusMonth()
            }
            MonthIntent.AddExpenseClicked -> navigator.navigate(BudgetRoute.AddExpense)
            is MonthIntent.ExpenseClicked -> if (currentState.expenses.any { it.id == intent.expenseId }) {
                navigator.navigate(BudgetRoute.EditExpense(intent.expenseId))
            }
            MonthIntent.CategoriesClicked -> navigator.navigate(BudgetRoute.Categories)
            MonthIntent.ImportFromSplitClicked -> navigator.navigate(BudgetRoute.PickSplitGroup)
            MonthIntent.ImportFromBankClicked -> navigator.navigate(BudgetRoute.ImportFromBank)
            MonthIntent.BackClicked -> navigator.back()
        }
    }

    private fun MonthSummary.toState(): MonthUiState {
        val total = totalSpent
        val limit = totalLimit
        val labels = categories.associate { it.category.id to it.category.toLabel() }
        return MonthUiState(
            isLoading = false,
            year = month.year,
            month = month.month.number,
            canGoForward = month < today().yearMonth,
            totalSpent = moneyFormatter.formatAbsolute(total),
            totalLimit = limit?.let(moneyFormatter::formatAbsolute),
            isOverTotalLimit = limit != null && total > limit,
            slices = categories.filter { it.spent.isPositive }.map { spending ->
                DonutSlice(spending.category.colorIndex, spending.spent.amountMinor.toFloat() / total.amountMinor)
            },
            categories = categories
                .filter { it.spent.isPositive || it.category.monthlyLimit != null }
                .map { it.toRow() },
            expenses = expenses.map { expense ->
                ExpenseRow(
                    id = expense.id.value,
                    title = expense.title,
                    amount = moneyFormatter.formatAbsolute(expense.amount),
                    category = labels.getValue(expense.categoryId),
                    day = expense.date.day,
                    isFromSplit = expense.fromSplit != null,
                    isFromBank = expense.fromBank != null,
                )
            },
        )
    }

    private fun CategorySpending.toRow(): CategoryRow {
        val limit = category.monthlyLimit
        return CategoryRow(
            id = category.id.value,
            label = category.toLabel(),
            spent = moneyFormatter.formatAbsolute(spent),
            limit = limit?.let(moneyFormatter::formatAbsolute),
            remaining = remaining?.let(moneyFormatter::formatAbsolute),
            progress = limit?.let { (spent.amountMinor.toFloat() / it.amountMinor).coerceAtMost(1f) },
            isOverLimit = isOverLimit,
        )
    }
}
