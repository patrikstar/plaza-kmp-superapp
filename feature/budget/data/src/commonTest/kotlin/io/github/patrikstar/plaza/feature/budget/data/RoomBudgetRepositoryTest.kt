package io.github.patrikstar.plaza.feature.budget.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.budget.domain.BankImport
import io.github.patrikstar.plaza.feature.budget.domain.BudgetErrorCodes
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryPreset
import io.github.patrikstar.plaza.feature.budget.domain.SplitExpenseRef
import io.github.patrikstar.plaza.feature.budget.domain.SplitImport
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class RoomBudgetRepositoryTest {

    private val settings = MutableStateFlow(AppSettings(defaultCurrency = Currency.UAH))
    private val database = inMemoryDatabase()
    private val repository = RoomBudgetRepository(
        database.budgetDao(),
        object : AppSettingsSource {
            override val settings = this@RoomBudgetRepositoryTest.settings
        },
    )

    @AfterTest
    fun close() {
        database.close()
    }

    @Test
    fun firstOpenCreatesTheBudgetInTheDefaultCurrencyWithPresetCategories() = runTest {
        assertEquals(Currency.UAH, repository.observeCurrency().first())

        val categories = repository.observeCategories().first()
        assertEquals(CategoryPreset.entries, categories.map { it.preset })
        assertEquals((0 until CategoryPreset.entries.size).toList(), categories.map { it.colorIndex })
    }

    @Test
    fun aNewBudgetIsCreatedAfterTheDatabaseIsEmptied() = runTest {
        repository.observeCurrency().first()
        settings.value = AppSettings(defaultCurrency = Currency.EUR)

        database.clearAllTables()

        assertEquals(Currency.EUR, repository.observeCurrency().first())
        assertEquals(CategoryPreset.entries, repository.observeCategories().first().map { it.preset })
    }

    @Test
    fun theCurrencyStaysWhenTheDefaultChangesLater() = runTest {
        repository.observeCurrency().first()

        settings.value = AppSettings(defaultCurrency = Currency.EUR)

        assertEquals(Currency.UAH, repository.observeCurrency().first())
    }

    @Test
    fun aMonthCountsOnlyItsOwnExpensesAgainstTheLimits() = runTest {
        val groceries = category(CategoryPreset.Groceries)
        repository.updateCategory(groceries, name = "", monthlyLimit = uah(1_000_00)).getOrThrow()
        repository.addExpense(draft(groceries, uah(700_00), LocalDate(2026, 12, 1))).getOrThrow()
        repository.addExpense(draft(groceries, uah(400_00), LocalDate(2026, 12, 31))).getOrThrow()
        repository.addExpense(draft(groceries, uah(999_00), LocalDate(2026, 11, 30))).getOrThrow()

        val december = repository.observeMonth(YearMonth(2026, 12)).first()

        val spending = december.categories.first { it.category.id == groceries }
        assertEquals(uah(1_100_00), spending.spent)
        assertTrue(spending.isOverLimit)
        assertEquals(uah(1_100_00), december.totalSpent)
        assertEquals(listOf(LocalDate(2026, 12, 31), LocalDate(2026, 12, 1)), december.expenses.map { it.date })
    }

    @Test
    fun theMonthFollowsChanges() = runTest {
        val dining = category(CategoryPreset.Dining)
        repository.observeMonth(YearMonth(2026, 12)).test {
            assertEquals(Money.zero(Currency.UAH), awaitItem().totalSpent)

            repository.addExpense(draft(dining, uah(250_00), LocalDate(2026, 12, 5))).getOrThrow()

            assertEquals(uah(250_00), awaitItem().totalSpent)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAmountInAnotherCurrencyIsRefused() = runTest {
        val result = repository.addExpense(draft(category(CategoryPreset.Other), Money(10_00, Currency.EUR)))

        assertEquals(BudgetErrorCodes.CURRENCY_MISMATCH, (result as Outcome.Failure).error.code)
    }

    @Test
    fun anUnknownCategoryOrExpenseIsNotFound() = runTest {
        val added = repository.addExpense(draft(CategoryId(999), uah(10_00)))
        val updated = repository.updateExpense(BudgetExpenseId(999), draft(category(CategoryPreset.Other), uah(1)))

        assertEquals(CommonErrorCodes.NOT_FOUND, (added as Outcome.Failure).error.code)
        assertEquals(CommonErrorCodes.NOT_FOUND, (updated as Outcome.Failure).error.code)
    }

    @Test
    fun editingAnImportedExpenseKeepsWhereItCameFrom() = runTest {
        val other = category(CategoryPreset.Other)
        repository.importFromSplit(listOf(SplitImport(REF, draft(other, uah(300_00))))).getOrThrow()
        val id = repository.observeMonth(YearMonth(2026, 12)).first().expenses.single().id

        repository.updateExpense(id, draft(other, uah(320_00), title = "Hotel")).getOrThrow()

        val edited = repository.observeExpense(id).first()!!
        assertEquals("Hotel", edited.title)
        assertEquals(REF, edited.fromSplit)
    }

    @Test
    fun aSplitExpenseIsImportedOnlyOnce() = runTest {
        val other = category(CategoryPreset.Other)
        val import = SplitImport(REF, draft(other, uah(300_00)))

        assertEquals(1, repository.importFromSplit(listOf(import)).getOrThrow())
        assertEquals(0, repository.importFromSplit(listOf(import)).getOrThrow())

        assertEquals(setOf(REF.expenseId), repository.observeImportedFromSplit(REF.groupId).first())
        assertEquals(setOf(REF), repository.observeSplitExpenses().first())
        assertEquals(1, repository.observeMonth(YearMonth(2026, 12)).first().expenses.size)
    }

    @Test
    fun aDeletedImportCanBeImportedAgain() = runTest {
        val other = category(CategoryPreset.Other)
        repository.importFromSplit(listOf(SplitImport(REF, draft(other, uah(300_00))))).getOrThrow()
        val id = repository.observeMonth(YearMonth(2026, 12)).first().expenses.single().id

        repository.deleteExpense(id).getOrThrow()

        assertNull(repository.observeExpense(id).first())
        assertEquals(emptySet(), repository.observeImportedFromSplit(REF.groupId).first())
    }

    @Test
    fun aCardPaymentIsImportedOnceAndKeepsWhereItCameFromOnEdit() = runTest {
        val groceries = category(CategoryPreset.Groceries)
        val import = BankImport("tx-1", draft(groceries, uah(845_20), title = "Green Basket"))

        assertEquals(1, repository.importFromBank(listOf(import)).getOrThrow())
        assertEquals(0, repository.importFromBank(listOf(import)).getOrThrow())
        val id = repository.observeMonth(YearMonth(2026, 12)).first().expenses.single().id
        repository.updateExpense(id, draft(groceries, uah(800_00), title = "Groceries")).getOrThrow()

        val edited = repository.observeExpense(id).first()!!
        assertEquals("tx-1", edited.fromBank)
        assertNull(edited.fromSplit)
        assertEquals(setOf("tx-1"), repository.observeImportedFromBank().first())
    }

    @Test
    fun aDeletedCardPaymentCanBeImportedAgain() = runTest {
        val groceries = category(CategoryPreset.Groceries)
        repository.importFromBank(listOf(BankImport("tx-1", draft(groceries, uah(845_20))))).getOrThrow()
        val id = repository.observeMonth(YearMonth(2026, 12)).first().expenses.single().id

        repository.deleteExpense(id).getOrThrow()

        assertEquals(emptySet(), repository.observeImportedFromBank().first())
    }

    @Test
    fun aNewCategoryGoesLastWithTheNextColor() = runTest {
        val id = repository.addCategory("  Pets ", monthlyLimit = uah(500_00)).getOrThrow()

        val added = repository.observeCategories().first().last()
        assertEquals(id, added.id)
        assertEquals("Pets", added.name)
        assertEquals(CategoryPreset.entries.size % 8, added.colorIndex)
        assertEquals(uah(500_00), added.monthlyLimit)
    }

    @Test
    fun aPresetKeepsItsNameButTakesTheLimit() = runTest {
        val health = category(CategoryPreset.Health)

        repository.updateCategory(health, name = "Renamed", monthlyLimit = uah(200_00)).getOrThrow()
        repository.updateCategory(health, name = "", monthlyLimit = null).getOrThrow()

        val stored = repository.observeCategories().first().first { it.id == health }
        assertEquals("", stored.name)
        assertEquals(CategoryPreset.Health, stored.preset)
        assertNull(stored.monthlyLimit)
    }

    private suspend fun category(preset: CategoryPreset): CategoryId =
        repository.observeCategories().first().first { it.preset == preset }.id

    private fun draft(
        category: CategoryId,
        amount: Money,
        date: LocalDate = LocalDate(2026, 12, 19),
        title: String = "Expense",
    ) = BudgetExpenseDraft(categoryId = category, title = title, amount = amount, date = date)

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private companion object {
        val REF = SplitExpenseRef(groupId = "lviv", expenseId = "e1")
    }
}
