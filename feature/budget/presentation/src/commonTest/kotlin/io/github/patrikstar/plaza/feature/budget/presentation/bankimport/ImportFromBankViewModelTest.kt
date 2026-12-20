package io.github.patrikstar.plaza.feature.budget.presentation.bankimport

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.budget.domain.ImportCardPayments
import io.github.patrikstar.plaza.feature.budget.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeBudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeCardPayments
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.budget.presentation.testing.Home
import io.github.patrikstar.plaza.feature.budget.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.budget.presentation.testing.uah
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class ImportFromBankViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val payments = FakeCardPayments().apply {
        payments.value = listOf(
            payment("p1", uah(845_20), "groceries", LocalDate(2026, 12, 18)),
            payment("p2", uah(140_00), "dining", LocalDate(2026, 12, 17)),
            payment("p3", uah(99_00), "groceries", LocalDate(2026, 12, 16)),
        )
    }
    private val navigator = Navigator(Home)

    private fun open(): ImportFromBankViewModel {
        navigator.navigate(BudgetRoute.ImportFromBank)
        val today = { TODAY }
        val useCase = ImportCardPayments(repository, payments, { _, _ -> error("Same currency: no rate") }, today)
        return ImportFromBankViewModel(payments, repository, today, useCase, FakeMoneyFormatter, navigator)
    }

    @Test
    fun everythingNotImportedYetStartsSelectedInItsCategory() {
        repository.importedFromBank.value = setOf("p2")

        val state = open().state.value

        assertFalse(state.isLoading)
        assertFalse(state.needsConversion)
        assertEquals("UAH", state.budgetCurrencyCode)
        // Dining isn't in the fake budget: the payment falls back to Other.
        assertEquals(listOf("groceries", "other", "groceries"), state.items.map { it.category.presetKey })
        assertEquals(listOf(false, true, false), state.items.map { it.isImported })
        assertEquals(2, state.selectedCount)
        assertEquals(
            ImportPaymentItem("p1", "Shop p1", "UAH 84520", "4821", 18, 12, state.items[0].category, false, true),
            state.items[0],
        )
    }

    @Test
    fun importsTheSelectionAndStays() = runTest {
        val viewModel = open()
        viewModel.onIntent(ImportFromBankIntent.ItemToggled("p2"))

        viewModel.effects.test {
            viewModel.onIntent(ImportFromBankIntent.ImportClicked)
            assertEquals(ImportFromBankEffect.Imported(2), awaitItem())
        }

        assertEquals(listOf("p1", "p3"), repository.bankBatches.single().map { it.transactionId })
        assertEquals(BudgetRoute.ImportFromBank, navigator.current)
        assertEquals(listOf(true, false, true), viewModel.state.value.items.map { it.isImported })
        assertEquals(0, viewModel.state.value.selectedCount)
    }

    @Test
    fun theSelectionSurvivesANewPayment() {
        val viewModel = open()
        viewModel.onIntent(ImportFromBankIntent.ItemToggled("p1"))

        payments.payments.value += payment("p4", uah(10_00), null, TODAY)

        val items = viewModel.state.value.items
        assertEquals(listOf(false, true, true, true), items.map { it.isSelected })
    }

    @Test
    fun anImportedPaymentCannotBeUnchecked() {
        repository.importedFromBank.value = setOf("p1")
        val viewModel = open()

        viewModel.onIntent(ImportFromBankIntent.ItemToggled("p1"))

        assertTrue(viewModel.state.value.items.first().isSelected)
    }

    @Test
    fun aPaymentInAnotherCurrencyAsksForConversion() {
        payments.payments.value += payment("p4", Money(10_00, Currency.EUR), "dining", TODAY)

        assertTrue(open().state.value.needsConversion)
    }

    @Test
    fun nothingToImportWhenEverythingIsInTheBudget() {
        repository.importedFromBank.value = setOf("p1", "p2", "p3")

        val state = open().state.value

        assertTrue(state.hasNothingToImport)
        assertFalse(state.canImport)
    }

    @Test
    fun backLeavesTheScreen() {
        val viewModel = open()

        viewModel.onIntent(ImportFromBankIntent.BackClicked)

        assertEquals(Home, navigator.current)
    }

    private fun payment(id: String, amount: Money, categoryKey: String?, date: LocalDate) =
        CardPayment(
            id = id,
            merchant = "Shop $id",
            amount = amount,
            date = date,
            categoryKey = categoryKey,
            cardLast4 = "4821",
        )
}
