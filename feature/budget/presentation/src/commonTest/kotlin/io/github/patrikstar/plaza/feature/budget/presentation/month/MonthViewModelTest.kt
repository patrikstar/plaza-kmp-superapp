package io.github.patrikstar.plaza.feature.budget.presentation.month

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.domain.SplitExpenseRef
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeBudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.budget.presentation.testing.GROCERIES
import io.github.patrikstar.plaza.feature.budget.presentation.testing.Home
import io.github.patrikstar.plaza.feature.budget.presentation.testing.OTHER
import io.github.patrikstar.plaza.feature.budget.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.budget.presentation.testing.uah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class MonthViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val navigator = Navigator(Home).apply { navigate(BudgetRoute.Month) }

    private fun viewModel() = MonthViewModel(repository, FakeMoneyFormatter, { TODAY }, navigator)

    @Test
    fun opensOnTheCurrentMonthWithItsSpending() {
        repository.expenses.value = listOf(
            expense(1, GROCERIES.id.value, 600_00, TODAY),
            expense(2, OTHER.id.value, 200_00, LocalDate(2026, 12, 2), fromSplit = true),
            expense(3, OTHER.id.value, 999_00, LocalDate(2026, 11, 2)),
        )

        val state = viewModel().state.value

        assertEquals(2026 to 12, state.year to state.month)
        assertFalse(state.canGoForward)
        assertEquals("UAH 80000", state.totalSpent)
        assertEquals("UAH 100000", state.totalLimit)
        assertEquals(listOf(DonutSlice(0, 0.75f), DonutSlice(1, 0.25f)), state.slices)
        assertEquals(listOf(1L, 2L), state.expenses.map { it.id })
        assertTrue(state.expenses.last().isFromSplit)
    }

    @Test
    fun categoriesWithoutSpendingOrLimitAreLeftOut() {
        val state = viewModel().state.value

        // Groceries has a limit; Other and Pets have neither a limit nor spending.
        assertEquals(listOf(GROCERIES.id.value), state.categories.map { it.id })
        assertEquals(0f, state.categories.single().progress)
    }

    @Test
    fun aCategoryOverItsLimitIsFullAndSaysByHowMuch() {
        repository.expenses.value = listOf(expense(1, GROCERIES.id.value, 1_250_00, TODAY))

        val row = viewModel().state.value.categories.first()

        assertEquals(
            CategoryRow(
                id = 1,
                label = CategoryLabel("groceries", "", 0),
                spent = "UAH 125000",
                limit = "UAH 100000",
                remaining = "UAH 25000",
                progress = 1f,
                isOverLimit = true,
            ),
            row,
        )
    }

    @Test
    fun goesBackAMonthButNotPastTheCurrentOne() {
        repository.expenses.value = listOf(expense(1, OTHER.id.value, 50_00, LocalDate(2026, 11, 30)))
        val viewModel = viewModel()

        viewModel.onIntent(MonthIntent.NextMonthClicked)
        assertEquals(12, viewModel.state.value.month)

        viewModel.onIntent(MonthIntent.PreviousMonthClicked)
        assertEquals(11, viewModel.state.value.month)
        assertTrue(viewModel.state.value.canGoForward)
        assertEquals("UAH 5000", viewModel.state.value.totalSpent)

        viewModel.onIntent(MonthIntent.NextMonthClicked)
        assertEquals(12, viewModel.state.value.month)
    }

    @Test
    fun opensTheFormsAndTheImport() {
        repository.expenses.value = listOf(expense(7, OTHER.id.value, 1, TODAY))
        val viewModel = viewModel()

        viewModel.onIntent(MonthIntent.ExpenseClicked(7))
        assertEquals(BudgetRoute.EditExpense(7), navigator.current)
        navigator.back()

        viewModel.onIntent(MonthIntent.ExpenseClicked(404))
        assertEquals(BudgetRoute.Month, navigator.current)

        viewModel.onIntent(MonthIntent.ImportFromSplitClicked)
        assertEquals(BudgetRoute.PickSplitGroup, navigator.current)
        navigator.back()

        viewModel.onIntent(MonthIntent.ImportFromBankClicked)
        assertEquals(BudgetRoute.ImportFromBank, navigator.current)
    }

    private fun expense(id: Long, categoryId: Long, minor: Long, date: LocalDate, fromSplit: Boolean = false) =
        BudgetExpense(
            id = BudgetExpenseId(id),
            categoryId = CategoryId(categoryId),
            title = "Expense $id",
            amount = uah(minor),
            date = date,
            fromSplit = if (fromSplit) SplitExpenseRef("lviv", "e$id") else null,
        )
}
