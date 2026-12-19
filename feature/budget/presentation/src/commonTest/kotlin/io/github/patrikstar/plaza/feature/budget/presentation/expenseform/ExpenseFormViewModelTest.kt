package io.github.patrikstar.plaza.feature.budget.presentation.expenseform

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.presentation.TitleError
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeBudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.testing.GROCERIES
import io.github.patrikstar.plaza.feature.budget.presentation.testing.Home
import io.github.patrikstar.plaza.feature.budget.presentation.testing.OTHER
import io.github.patrikstar.plaza.feature.budget.presentation.testing.PETS
import io.github.patrikstar.plaza.feature.budget.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.budget.presentation.testing.uah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class ExpenseFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val navigator = Navigator(Home)

    private fun open(route: BudgetRoute.ExpenseForm): ExpenseFormViewModel {
        navigator.navigate(BudgetRoute.Month)
        navigator.navigate(route)
        return ExpenseFormViewModel(route, repository, { TODAY }, navigator)
    }

    @Test
    fun aNewExpenseStartsEmptyInTheFirstCategoryWithoutErrors() {
        val state = open(BudgetRoute.AddExpense).state.value

        assertFalse(state.isLoading)
        assertEquals(GROCERIES.id.value, state.selectedCategoryId)
        assertEquals("UAH", state.currencyCode)
        assertEquals(Triple(2026, 12, 19), Triple(state.year, state.month, state.day))
        assertNull(state.titleError)
        assertNull(state.amountError)
        assertFalse(state.canSave)
    }

    @Test
    fun savingAValidExpenseAddsItAndCloses() {
        val viewModel = open(BudgetRoute.AddExpense)

        viewModel.onIntent(ExpenseFormIntent.TitleChanged(" Vet "))
        viewModel.onIntent(ExpenseFormIntent.AmountChanged("120,50"))
        viewModel.onIntent(ExpenseFormIntent.CategorySelected(PETS.id.value))
        assertTrue(viewModel.state.value.canSave)
        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(listOf(BudgetExpenseDraft(PETS.id, "Vet", uah(120_50), TODAY)), repository.added)
        assertEquals(BudgetRoute.Month, navigator.current)
    }

    @Test
    fun saveShowsEveryErrorOfAnIncompleteForm() {
        val viewModel = open(BudgetRoute.AddExpense)

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(TitleError.Required, viewModel.state.value.titleError)
        assertEquals(AmountInputError.Required, viewModel.state.value.amountError)
        assertTrue(repository.added.isEmpty())
    }

    @Test
    fun editingKeepsTheDateAndCanDelete() {
        val date = LocalDate(2026, 11, 3)
        repository.expenses.value = listOf(BudgetExpense(BudgetExpenseId(5), OTHER.id, "Taxi", uah(300_00), date))
        val viewModel = open(BudgetRoute.EditExpense(5))
        assertEquals("300", viewModel.state.value.amount)
        assertEquals(OTHER.id.value, viewModel.state.value.selectedCategoryId)

        viewModel.onIntent(ExpenseFormIntent.AmountChanged("310"))
        viewModel.onIntent(ExpenseFormIntent.SaveClicked)
        assertEquals(
            listOf(BudgetExpenseId(5) to BudgetExpenseDraft(OTHER.id, "Taxi", uah(310_00), date)),
            repository.updated,
        )

        navigator.navigate(BudgetRoute.EditExpense(5))
        viewModel.onIntent(ExpenseFormIntent.DeleteClicked)
        assertEquals(ExpenseFormDialog.ConfirmDelete, viewModel.overlays.value.dialog)
        viewModel.onIntent(ExpenseFormIntent.DeleteConfirmed)
        assertEquals(listOf(BudgetExpenseId(5)), repository.deleted)
    }

    @Test
    fun aDeletedExpenseIsNotFound() {
        val viewModel = open(BudgetRoute.EditExpense(404))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }
}
