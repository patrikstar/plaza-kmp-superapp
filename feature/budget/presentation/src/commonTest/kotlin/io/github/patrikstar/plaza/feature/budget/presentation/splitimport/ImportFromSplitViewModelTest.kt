package io.github.patrikstar.plaza.feature.budget.presentation.splitimport

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.domain.ImportSplitExpenses
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeBudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeSplitSource
import io.github.patrikstar.plaza.feature.budget.presentation.testing.GROCERIES
import io.github.patrikstar.plaza.feature.budget.presentation.testing.Home
import io.github.patrikstar.plaza.feature.budget.presentation.testing.OTHER
import io.github.patrikstar.plaza.feature.budget.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.split.api.SplitExpenseShare
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.feature.split.api.SplitGroupSummary
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ImportFromSplitViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val split = FakeSplitSource().apply {
        groups.value = listOf(
            SplitGroupShares(
                group = SplitGroupSummary("lviv", "Weekend in Lviv", Currency.UAH),
                shares = listOf(share("e1", 400_00), share("e2", 670_00), share("e3", 300_00)),
            ),
        )
    }
    private val navigator = Navigator(Home)

    private fun open(groupId: String = "lviv"): ImportFromSplitViewModel {
        navigator.navigate(BudgetRoute.ImportFromSplit(groupId))
        val useCase = ImportSplitExpenses(repository, split, { _, _ -> error("Same currency: no rate") }, { TODAY })
        return ImportFromSplitViewModel(groupId, split, repository, useCase, FakeMoneyFormatter, navigator)
    }

    @Test
    fun everythingNotImportedYetStartsSelectedInOther() {
        repository.imported.value = setOf("e2")

        val state = open().state.value

        assertEquals("Weekend in Lviv", state.groupName)
        assertFalse(state.needsConversion)
        assertEquals(OTHER.id.value, state.selectedCategoryId)
        assertEquals(listOf(true, true, true), state.items.map { it.isSelected })
        assertEquals(listOf(false, true, false), state.items.map { it.isImported })
        assertEquals(2, state.selectedCount)
    }

    @Test
    fun importsTheSelectionIntoTheChosenCategoryAndStays() = runTest {
        val viewModel = open()
        viewModel.onIntent(ImportFromSplitIntent.ItemToggled("e2"))
        viewModel.onIntent(ImportFromSplitIntent.CategorySelected(GROCERIES.id.value))

        viewModel.effects.test {
            viewModel.onIntent(ImportFromSplitIntent.ImportClicked)
            assertEquals(ImportFromSplitEffect.Imported(2), awaitItem())
        }

        val batch = repository.importedBatches.single()
        assertEquals(listOf("e1", "e3"), batch.map { it.ref.expenseId })
        assertTrue(batch.all { it.draft.categoryId == GROCERIES.id })
        assertEquals(BudgetRoute.ImportFromSplit("lviv"), navigator.current)
        // The imported rows follow the repository: nothing is left to import but the unchecked one.
        assertEquals(listOf(true, false, true), viewModel.state.value.items.map { it.isImported })
        assertEquals(0, viewModel.state.value.selectedCount)
    }

    @Test
    fun anUncheckedItemStaysUncheckedWhenTheGroupChanges() {
        val viewModel = open()
        viewModel.onIntent(ImportFromSplitIntent.ItemToggled("e1"))

        split.groups.value = split.groups.value.map { it.copy(shares = it.shares + share("e4", 1_00)) }

        assertEquals(listOf(false, true, true, true), viewModel.state.value.items.map { it.isSelected })
    }

    @Test
    fun anExpenseWhosePaymentIsInTheBudgetWaitsToBeChecked() {
        repository.importedFromBank.value = setOf("p1")
        split.groups.value = split.groups.value.map { group ->
            group.copy(shares = listOf(share("e1", 400_00).copy(bankPaymentId = "p1"), share("e2", 670_00)))
        }
        val viewModel = open()

        assertEquals(listOf(true, false), viewModel.state.value.items.map { it.isPaymentImported })
        assertEquals(listOf(false, true), viewModel.state.value.items.map { it.isSelected })

        viewModel.onIntent(ImportFromSplitIntent.ItemToggled("e1"))
        assertEquals(2, viewModel.state.value.selectedCount)
    }

    @Test
    fun aMissingGroupIsNotFound() {
        val viewModel = open("gone")

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    private fun share(id: String, minor: Long) = SplitExpenseShare(id, "Expense $id", Money(minor, Currency.UAH))
}
