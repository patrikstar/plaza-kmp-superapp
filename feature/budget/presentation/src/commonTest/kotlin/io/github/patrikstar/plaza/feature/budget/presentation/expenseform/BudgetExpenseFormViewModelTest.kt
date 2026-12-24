package io.github.patrikstar.plaza.feature.budget.presentation.expenseform

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.presentation.BudgetTitleError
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

class BudgetExpenseFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val navigator = Navigator(Home)

    private fun open(route: BudgetRoute.ExpenseForm): BudgetExpenseFormViewModel {
        navigator.navigate(BudgetRoute.Month)
        navigator.navigate(route)
        return BudgetExpenseFormViewModel(route, repository, { TODAY }, navigator)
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

        viewModel.onIntent(BudgetExpenseFormIntent.TitleChanged(" Vet "))
        viewModel.onIntent(BudgetExpenseFormIntent.AmountChanged("120,50"))
        viewModel.onIntent(BudgetExpenseFormIntent.CategorySelected(PETS.id.value))
        assertTrue(viewModel.state.value.canSave)
        viewModel.onIntent(BudgetExpenseFormIntent.SaveClicked)

        assertEquals(listOf(BudgetExpenseDraft(PETS.id, "Vet", uah(120_50), TODAY)), repository.added)
        assertEquals(BudgetRoute.Month, navigator.current)
    }

    @Test
    fun saveShowsEveryErrorOfAnIncompleteForm() {
        val viewModel = open(BudgetRoute.AddExpense)

        viewModel.onIntent(BudgetExpenseFormIntent.SaveClicked)

        assertEquals(BudgetTitleError.Required, viewModel.state.value.titleError)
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

        viewModel.onIntent(BudgetExpenseFormIntent.AmountChanged("310"))
        viewModel.onIntent(BudgetExpenseFormIntent.SaveClicked)
        assertEquals(
            listOf(BudgetExpenseId(5) to BudgetExpenseDraft(OTHER.id, "Taxi", uah(310_00), date)),
            repository.updated,
        )

        navigator.navigate(BudgetRoute.EditExpense(5))
        viewModel.onIntent(BudgetExpenseFormIntent.DeleteClicked)
        assertEquals(BudgetExpenseFormDialog.ConfirmDelete, viewModel.overlays.value.dialog)
        viewModel.onIntent(BudgetExpenseFormIntent.DeleteConfirmed)
        assertEquals(listOf(BudgetExpenseId(5)), repository.deleted)
    }

    @Test
    fun aDeletedExpenseIsNotFound() {
        val viewModel = open(BudgetRoute.EditExpense(404))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }
}
