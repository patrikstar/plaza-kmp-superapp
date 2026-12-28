package io.github.patrikstar.plaza.feature.budget.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.budget.database.BudgetEntity
import io.github.patrikstar.plaza.feature.budget.database.CategoryEntity
import io.github.patrikstar.plaza.feature.budget.database.ExpenseEntity
import io.github.patrikstar.plaza.feature.budget.domain.BankImport
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetErrorCodes
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CATEGORY_COLOR_COUNT
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryPreset
import io.github.patrikstar.plaza.feature.budget.domain.MonthSummary
import io.github.patrikstar.plaza.feature.budget.domain.SplitExpenseRef
import io.github.patrikstar.plaza.feature.budget.domain.SplitImport
import io.github.patrikstar.plaza.feature.budget.domain.monthSummary
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/**
 * The budget in its Room database (ADR-026). The budget row and the preset categories are created on first use, in
 * the default currency from Settings at that moment.
 */
internal class RoomBudgetRepository(
    private val dao: BudgetDao,
    private val settings: AppSettingsSource,
) : BudgetRepository {

    override fun observeCurrency(): Flow<Currency> = afterCreated {
        budget().map { it.currency() }.distinctUntilChanged()
    }

    override fun observeCategories(): Flow<List<BudgetCategory>> = afterCreated {
        combine(budget(), dao.observeCategories()) { budget, categories ->
            categories.map { it.toDomain(budget.currency()) }
        }
    }

    override fun observeMonth(month: YearMonth): Flow<MonthSummary> = afterCreated {
        combine(
            budget(),
            dao.observeCategories(),
            dao.observeExpenses(month.firstDay.toEpochDays(), month.lastDay.toEpochDays()),
        ) { budget, categories, expenses ->
            val currency = budget.currency()
            monthSummary(
                month = month,
                currency = currency,
                categories = categories.map { it.toDomain(currency) },
                expenses = expenses.map { it.toDomain(currency) },
            )
        }
    }

    override fun observeExpense(id: BudgetExpenseId): Flow<BudgetExpense?> = afterCreated {
        combine(budget(), dao.observeExpense(id.value)) { budget, expense -> expense?.toDomain(budget.currency()) }
    }

    override suspend fun addExpense(expense: BudgetExpenseDraft): Outcome<BudgetExpenseId> = outcomeOf {
        checkFits(expense)
        BudgetExpenseId(dao.insertExpense(expense.toEntity()))
    }

    override suspend fun updateExpense(id: BudgetExpenseId, expense: BudgetExpenseDraft): Outcome<Unit> = outcomeOf {
        checkFits(expense)
        val stored = dao.expense(id.value) ?: throw NotFound("expense ${id.value}")
        // Where it came from stays: an edited Split expense is still the imported one.
        dao.updateExpense(
            expense.toEntity().copy(
                id = stored.id,
                splitGroupId = stored.splitGroupId,
                splitExpenseId = stored.splitExpenseId,
                bankTransactionId = stored.bankTransactionId,
            ),
        )
    }

    override suspend fun deleteExpense(id: BudgetExpenseId): Outcome<Unit> = outcomeOf {
        dao.deleteExpense(id.value)
    }

    override suspend fun addCategory(name: String, monthlyLimit: Money?): Outcome<CategoryId> = outcomeOf {
        require(name.isNotBlank()) { "A custom category needs a name" }
        monthlyLimit?.let { checkCurrency(it) }
        CategoryId(dao.appendCategory(name.trim(), monthlyLimit?.amountMinor, CATEGORY_COLOR_COUNT))
    }

    override suspend fun updateCategory(id: CategoryId, name: String, monthlyLimit: Money?): Outcome<Unit> =
        outcomeOf {
            monthlyLimit?.let { checkCurrency(it) }
            val stored = dao.category(id.value) ?: throw NotFound("category ${id.value}")
            val isPreset = stored.presetKey != null
            require(isPreset || name.isNotBlank()) { "A custom category needs a name" }
            dao.updateCategory(
                stored.copy(
                    name = if (isPreset) stored.name else name.trim(),
                    monthlyLimitMinor = monthlyLimit?.amountMinor,
                ),
            )
        }

    override fun observeImportedFromSplit(groupId: String): Flow<Set<String>> =
        dao.observeSplitExpenseIds(groupId).map { it.toSet() }

    override suspend fun importFromSplit(expenses: List<SplitImport>): Outcome<Int> = outcomeOf {
        expenses.forEach { checkFits(it.draft) }
        val entities = expenses.map { import ->
            import.draft.toEntity().copy(splitGroupId = import.ref.groupId, splitExpenseId = import.ref.expenseId)
        }
        dao.insertExpensesIfAbsent(entities).count { it != -1L }
    }

    override fun observeSplitExpenses(): Flow<Set<SplitExpenseRef>> =
        dao.observeSplitExpenses().map { rows -> rows.mapTo(HashSet()) { SplitExpenseRef(it.groupId, it.expenseId) } }

    override fun observeImportedFromBank(): Flow<Set<String>> = dao.observeBankTransactionIds().map { it.toSet() }

    override suspend fun importFromBank(expenses: List<BankImport>): Outcome<Int> = outcomeOf {
        expenses.forEach { checkFits(it.draft) }
        val entities = expenses.map { import -> import.draft.toEntity().copy(bankTransactionId = import.transactionId) }
        dao.insertExpensesIfAbsent(entities).count { it != -1L }
    }

    private fun <T> afterCreated(observe: () -> Flow<T>): Flow<T> = flow {
        createBudgetIfMissing()
        emitAll(observe())
    }

    /**
     * Asked every time, not remembered: a sign-out empties the database while the app runs (ADR-034). Two first calls
     * may both try to create the budget; the DAO's transaction makes the second one a no-op.
     */
    private suspend fun createBudgetIfMissing() {
        if (dao.budget() == null) {
            val currency = settings.settings.first().defaultCurrency
            dao.createBudget(
                BudgetEntity(currencyCode = currency.code, currencyFractionDigits = currency.fractionDigits),
                presetCategories(),
            )
        }
    }

    private fun budget(): Flow<BudgetEntity> = dao.observeBudget().filterNotNull()

    private suspend fun currency(): Currency {
        createBudgetIfMissing()
        return budget().first().currency()
    }

    private suspend fun checkFits(expense: BudgetExpenseDraft) {
        checkCurrency(expense.amount)
        dao.category(expense.categoryId.value) ?: throw NotFound("category ${expense.categoryId.value}")
    }

    private suspend fun checkCurrency(amount: Money) {
        if (amount.currency != currency()) throw CurrencyMismatch(amount.currency)
    }

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private class CurrencyMismatch(currency: Currency) : Exception("Not the budget currency: $currency"), CodedError {
        override val code: String = BudgetErrorCodes.CURRENCY_MISMATCH
    }
}

/** The categories a new budget starts with, colored in order. */
private fun presetCategories(): List<CategoryEntity> = CategoryPreset.entries.mapIndexed { index, preset ->
    CategoryEntity(
        name = "",
        presetKey = preset.key,
        colorIndex = index % CATEGORY_COLOR_COUNT,
        monthlyLimitMinor = null,
        position = index,
    )
}

private fun BudgetEntity.currency(): Currency = Currency(currencyCode, currencyFractionDigits)

private fun CategoryEntity.toDomain(currency: Currency): BudgetCategory {
    val preset = presetKey?.let(CategoryPreset::byKey)
    return BudgetCategory(
        id = CategoryId(id),
        // A preset from a newer app version this one doesn't know: its key is the best name there is.
        name = if (preset == null && name.isBlank()) presetKey.orEmpty() else name,
        preset = preset,
        colorIndex = colorIndex.mod(CATEGORY_COLOR_COUNT),
        monthlyLimit = monthlyLimitMinor?.let { Money(it, currency) },
    )
}

private fun ExpenseEntity.toDomain(currency: Currency): BudgetExpense = BudgetExpense(
    id = BudgetExpenseId(id),
    categoryId = CategoryId(categoryId),
    title = title,
    amount = Money(amountMinor, currency),
    date = LocalDate.fromEpochDays(dateEpochDay),
    fromSplit = splitRef(),
    fromBank = bankTransactionId,
)

private fun ExpenseEntity.splitRef(): SplitExpenseRef? {
    val groupId = splitGroupId ?: return null
    val expenseId = splitExpenseId ?: return null
    return SplitExpenseRef(groupId, expenseId)
}

private fun BudgetExpenseDraft.toEntity(): ExpenseEntity = ExpenseEntity(
    categoryId = categoryId.value,
    title = title.trim(),
    amountMinor = amount.amountMinor,
    dateEpochDay = date.toEpochDays(),
)
