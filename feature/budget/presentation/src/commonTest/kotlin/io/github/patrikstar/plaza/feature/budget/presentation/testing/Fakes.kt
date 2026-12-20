package io.github.patrikstar.plaza.feature.budget.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.budget.domain.BankImport
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryPreset
import io.github.patrikstar.plaza.feature.budget.domain.MonthSummary
import io.github.patrikstar.plaza.feature.budget.domain.SplitImport
import io.github.patrikstar.plaza.feature.budget.domain.monthSummary
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.feature.split.api.SplitGroupSummary
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 19)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

internal val GROCERIES = BudgetCategory(CategoryId(1), "", CategoryPreset.Groceries, 0, monthlyLimit = uah(1_000_00))
internal val OTHER = BudgetCategory(CategoryId(2), "", CategoryPreset.Other, 1, monthlyLimit = null)
internal val PETS = BudgetCategory(CategoryId(3), "Pets", null, 2, monthlyLimit = null)

/** A small in-memory budget in UAH: real streams, controlled by the test. */
internal class FakeBudgetRepository : BudgetRepository {
    val categories = MutableStateFlow(listOf(GROCERIES, OTHER, PETS))
    val expenses = MutableStateFlow<List<BudgetExpense>>(emptyList())
    val imported = MutableStateFlow<Set<String>>(emptySet())

    val added = mutableListOf<BudgetExpenseDraft>()
    val updated = mutableListOf<Pair<BudgetExpenseId, BudgetExpenseDraft>>()
    val deleted = mutableListOf<BudgetExpenseId>()
    val addedCategories = mutableListOf<Pair<String, Money?>>()
    val updatedCategories = mutableListOf<Triple<CategoryId, String, Money?>>()
    val importedBatches = mutableListOf<List<SplitImport>>()
    val importedFromBank = MutableStateFlow<Set<String>>(emptySet())
    val bankBatches = mutableListOf<List<BankImport>>()
    var writeError: AppError? = null

    override fun observeCurrency(): Flow<Currency> = MutableStateFlow(Currency.UAH)

    override fun observeCategories(): Flow<List<BudgetCategory>> = categories

    override fun observeMonth(month: YearMonth): Flow<MonthSummary> = combine(categories, expenses) { all, expenses ->
        monthSummary(month, Currency.UAH, all, expenses.filter { it.date.yearMonth == month })
    }

    override fun observeExpense(id: BudgetExpenseId): Flow<BudgetExpense?> =
        expenses.map { all -> all.firstOrNull { it.id == id } }

    override suspend fun addExpense(expense: BudgetExpenseDraft): Outcome<BudgetExpenseId> = write {
        added += expense
        BudgetExpenseId(added.size.toLong())
    }

    override suspend fun updateExpense(id: BudgetExpenseId, expense: BudgetExpenseDraft): Outcome<Unit> = write {
        if (expenses.value.none { it.id == id }) return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        updated += id to expense
    }

    override suspend fun deleteExpense(id: BudgetExpenseId): Outcome<Unit> = write { deleted += id }

    override suspend fun addCategory(name: String, monthlyLimit: Money?): Outcome<CategoryId> = write {
        addedCategories += name to monthlyLimit
        CategoryId(100)
    }

    override suspend fun updateCategory(id: CategoryId, name: String, monthlyLimit: Money?): Outcome<Unit> = write {
        updatedCategories += Triple(id, name, monthlyLimit)
    }

    override fun observeImportedFromSplit(groupId: String): Flow<Set<String>> = imported

    override suspend fun importFromSplit(expenses: List<SplitImport>): Outcome<Int> = write {
        importedBatches += expenses
        imported.value += expenses.map { it.ref.expenseId }
        expenses.size
    }

    override fun observeImportedFromBank(): Flow<Set<String>> = importedFromBank

    override suspend fun importFromBank(expenses: List<BankImport>): Outcome<Int> = write {
        bankBatches += expenses
        importedFromBank.value += expenses.map { it.transactionId }
        expenses.size
    }

    private inline fun <T> write(block: () -> T): Outcome<T> =
        writeError?.let { Outcome.Failure(it) } ?: Outcome.Success(block())
}

internal class FakeSplitSource : SplitExpensesSource {
    val groups = MutableStateFlow<List<SplitGroupShares>>(emptyList())

    override fun observeGroups(): Flow<List<SplitGroupSummary>> = groups.map { all -> all.map { it.group } }

    override fun observeMyShares(groupId: String): Flow<SplitGroupShares?> =
        groups.map { all -> all.firstOrNull { it.group.id == groupId } }
}

internal class FakeCardPayments : CardPaymentsSource {
    val payments = MutableStateFlow<List<CardPayment>>(emptyList())

    override fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>> =
        payments.map { all -> all.filter { it.date in from..to } }
}

internal object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String = "${money.currency.code} ${abs(money.amountMinor)}"
}
