package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.accounts.api.CardPayment
import io.github.patrikstar.plaza.feature.accounts.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class ImportCardPaymentsTest {

    private val repository = RecordingRepository()
    private val payments = listOf(
        payment("p1", uah(845_20), "groceries", LocalDate(2026, 12, 18)),
        payment("p2", eur(10_00), "dining", LocalDate(2026, 12, 17)),
        payment("p3", uah(99_00), null, LocalDate(2026, 12, 16)),
        payment("old", uah(50_00), "groceries", LocalDate(2026, 11, 1)),
    )
    private var rate: Outcome<ExchangeRate> = Outcome.Success(ExchangeRate(Currency.EUR, Currency.UAH, 455, 1))
    private val rateRequests = mutableListOf<Pair<Currency, Currency>>()

    private val useCase = ImportCardPayments(
        repository = repository,
        payments = CardPaymentsSource { from, to -> flowOf(payments.filter { it.date in from..to }) },
        rates = ExchangeRateSource { from, to ->
            rateRequests += from to to
            rate
        },
        today = { TODAY },
    )

    @Test
    fun eachPaymentGoesToItsCategoryOnTheDayItWasPaid() = runTest {
        val result = useCase(setOf("p1", "p2", "p3"))

        assertEquals(Outcome.Success(3), result)
        assertEquals(
            listOf(
                BankImport("p1", BudgetExpenseDraft(GROCERIES.id, "Shop p1", uah(845_20), LocalDate(2026, 12, 18))),
                BankImport("p2", BudgetExpenseDraft(DINING.id, "Shop p2", uah(455_00), LocalDate(2026, 12, 17))),
                BankImport("p3", BudgetExpenseDraft(OTHER.id, "Shop p3", uah(99_00), LocalDate(2026, 12, 16))),
            ),
            repository.imported,
        )
        assertEquals(listOf(Currency.EUR to Currency.UAH), rateRequests)
    }

    @Test
    fun paymentsAlreadyInTheBudgetOrOutsideTheWindowAreLeftOut() = runTest {
        repository.alreadyImported.value = setOf("p1")

        val result = useCase(setOf("p1", "p3", "old"))

        assertEquals(Outcome.Success(1), result)
        assertEquals(listOf("p3"), repository.imported.map { it.transactionId })
        assertTrue(rateRequests.isEmpty())
    }

    @Test
    fun nothingLeftToImportIsAnError() = runTest {
        repository.alreadyImported.value = setOf("p1")

        val result = useCase(setOf("p1", "old"))

        assertEquals(BudgetErrorCodes.NOTHING_TO_IMPORT, (result as Outcome.Failure).error.code)
    }

    @Test
    fun noRateWritesNothing() = runTest {
        rate = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))

        val result = useCase(setOf("p1", "p2"))

        assertEquals(ClientErrorCodes.NO_CONNECTION, (result as Outcome.Failure).error.code)
        assertTrue(repository.imported.isEmpty())
    }

    @Test
    fun theWindowIsTheLastThirtyDaysWithToday() {
        val window = ImportCardPayments.window(TODAY)

        assertEquals(LocalDate(2026, 11, 20), window.start)
        assertEquals(TODAY, window.endInclusive)
    }

    @Test
    fun anUnknownCategoryKeyFallsBackToOtherThenToTheFirstCategory() {
        assertEquals(DINING, CATEGORIES.categoryFor("dining"))
        assertEquals(OTHER, CATEGORIES.categoryFor("from-a-newer-app"))
        assertEquals(GROCERIES, listOf(GROCERIES, DINING).categoryFor(null))
        assertNull(emptyList<BudgetCategory>().categoryFor("dining"))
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

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private fun eur(minor: Long) = Money(minor, Currency.EUR)

    private class RecordingRepository : BudgetRepository {
        val imported = mutableListOf<BankImport>()
        val alreadyImported = MutableStateFlow<Set<String>>(emptySet())

        override fun observeCurrency(): Flow<Currency> = flowOf(Currency.UAH)

        override fun observeCategories(): Flow<List<BudgetCategory>> = flowOf(CATEGORIES)

        override fun observeImportedFromBank(): Flow<Set<String>> = alreadyImported

        override suspend fun importFromBank(expenses: List<BankImport>): Outcome<Int> {
            imported += expenses
            return Outcome.Success(expenses.size)
        }

        override fun observeImportedFromSplit(groupId: String): Flow<Set<String>> = error("Not used")

        override fun observeSplitExpenses(): Flow<Set<SplitExpenseRef>> = error("Not used")

        override suspend fun importFromSplit(expenses: List<SplitImport>): Outcome<Int> = error("Not used")

        override fun observeMonth(month: YearMonth): Flow<MonthSummary> = error("Not used")

        override fun observeExpense(id: BudgetExpenseId): Flow<BudgetExpense?> = error("Not used")

        override suspend fun addExpense(expense: BudgetExpenseDraft): Outcome<BudgetExpenseId> = error("Not used")

        override suspend fun updateExpense(id: BudgetExpenseId, expense: BudgetExpenseDraft): Outcome<Unit> =
            error("Not used")

        override suspend fun deleteExpense(id: BudgetExpenseId): Outcome<Unit> = error("Not used")

        override suspend fun addCategory(name: String, monthlyLimit: Money?): Outcome<CategoryId> = error("Not used")

        override suspend fun updateCategory(id: CategoryId, name: String, monthlyLimit: Money?): Outcome<Unit> =
            error("Not used")
    }

    private companion object {
        val TODAY = LocalDate(2026, 12, 19)
        val GROCERIES = BudgetCategory(CategoryId(1), "", CategoryPreset.Groceries, 0, null)
        val DINING = BudgetCategory(CategoryId(2), "", CategoryPreset.Dining, 1, null)
        val OTHER = BudgetCategory(CategoryId(3), "", CategoryPreset.Other, 2, null)
        val CATEGORIES = listOf(GROCERIES, DINING, OTHER)
    }
}
