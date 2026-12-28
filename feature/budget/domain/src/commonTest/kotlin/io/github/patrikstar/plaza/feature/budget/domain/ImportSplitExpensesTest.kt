package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.split.api.SplitExpenseShare
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.feature.split.api.SplitGroupSummary
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class ImportSplitExpensesTest {

    private val repository = RecordingRepository(currency = Currency.UAH)
    private var groupCurrency = Currency.UAH
    private var rate: Outcome<ExchangeRate> = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
    private val rateRequests = mutableListOf<Pair<Currency, Currency>>()

    private val split = object : SplitExpensesSource {
        override fun observeGroups(): Flow<List<SplitGroupSummary>> = flowOf(emptyList())

        override fun observeMyShares(groupId: String): Flow<SplitGroupShares?> = flowOf(
            if (groupId != GROUP) {
                null
            } else {
                SplitGroupShares(
                    group = SplitGroupSummary(GROUP, "Lviv", groupCurrency),
                    shares = listOf(share("e1", 400_00), share("e2", 670_00), share("e3", 1)),
                )
            },
        )
    }

    private val useCase = ImportSplitExpenses(
        repository = repository,
        split = split,
        rates = ExchangeRateSource { from, to ->
            rateRequests += from to to
            rate
        },
        today = { TODAY },
    )

    @Test
    fun mySharesOfTheSelectedExpensesGoInTodayInTheChosenCategory() = runTest {
        val result = useCase(ImportSplitExpenses.Params(GROUP, setOf("e1", "e2"), CATEGORY))

        assertEquals(Outcome.Success(2), result)
        assertEquals(
            listOf(
                SplitImport(
                    SplitExpenseRef(GROUP, "e1"),
                    BudgetExpenseDraft(CATEGORY, "Expense e1", uah(400_00), TODAY),
                ),
                SplitImport(
                    SplitExpenseRef(GROUP, "e2"),
                    BudgetExpenseDraft(CATEGORY, "Expense e2", uah(670_00), TODAY),
                ),
            ),
            repository.imported,
        )
        assertTrue(rateRequests.isEmpty())
    }

    @Test
    fun expensesAlreadyInTheBudgetAreLeftOut() = runTest {
        repository.alreadyImported.value = setOf("e1")

        useCase(ImportSplitExpenses.Params(GROUP, setOf("e1", "e2"), CATEGORY))

        assertEquals(listOf("e2"), repository.imported.map { it.ref.expenseId })
    }

    @Test
    fun nothingLeftToImportIsAnError() = runTest {
        repository.alreadyImported.value = setOf("e1")

        val result = useCase(ImportSplitExpenses.Params(GROUP, setOf("e1"), CATEGORY))

        assertEquals(BudgetErrorCodes.NOTHING_TO_IMPORT, (result as Outcome.Failure).error.code)
    }

    @Test
    fun anotherCurrencyIsConvertedAtTodaysRate() = runTest {
        groupCurrency = Currency.EUR
        rate = Outcome.Success(ExchangeRate.parse(Currency.EUR, Currency.UAH, "48.5"))

        useCase(ImportSplitExpenses.Params(GROUP, setOf("e1", "e3"), CATEGORY))

        assertEquals(listOf(Currency.EUR to Currency.UAH), rateRequests)
        // 400.00 EUR → 19 400.00 UAH; 0.01 EUR → 0.485 UAH, half-even to 0.48.
        assertEquals(listOf(uah(19_400_00), uah(48)), repository.imported.map { it.draft.amount })
    }

    @Test
    fun withoutARateNothingIsImported() = runTest {
        groupCurrency = Currency.EUR

        val result = useCase(ImportSplitExpenses.Params(GROUP, setOf("e1"), CATEGORY))

        assertEquals(ClientErrorCodes.NO_CONNECTION, (result as Outcome.Failure).error.code)
        assertTrue(repository.imported.isEmpty())
    }

    @Test
    fun aMissingGroupIsNotFound() = runTest {
        val result = useCase(ImportSplitExpenses.Params("gone", setOf("e1"), CATEGORY))

        assertEquals(CommonErrorCodes.NOT_FOUND, (result as Outcome.Failure).error.code)
    }

    private fun share(id: String, minor: Long) =
        SplitExpenseShare(expenseId = id, title = "Expense $id", myShare = Money(minor, groupCurrency))

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private class RecordingRepository(private val currency: Currency) : BudgetRepository {
        val imported = mutableListOf<SplitImport>()
        val alreadyImported = MutableStateFlow<Set<String>>(emptySet())

        override fun observeCurrency(): Flow<Currency> = flowOf(currency)

        override fun observeImportedFromSplit(groupId: String): Flow<Set<String>> = alreadyImported

        override fun observeSplitExpenses(): Flow<Set<SplitExpenseRef>> = error("Not used")

        override suspend fun importFromSplit(expenses: List<SplitImport>): Outcome<Int> {
            imported += expenses
            return Outcome.Success(expenses.size)
        }

        override fun observeCategories(): Flow<List<BudgetCategory>> = error("Not used")

        override fun observeImportedFromBank(): Flow<Set<String>> = error("Not used")

        override suspend fun importFromBank(expenses: List<BankImport>): Outcome<Int> = error("Not used")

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
        const val GROUP = "lviv"
        val CATEGORY = CategoryId(1)
        val TODAY = LocalDate(2026, 12, 19)
    }
}
