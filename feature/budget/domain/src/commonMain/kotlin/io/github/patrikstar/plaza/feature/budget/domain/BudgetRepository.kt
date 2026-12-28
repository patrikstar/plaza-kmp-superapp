package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.YearMonth

/**
 * The user's budget, kept on the device (ADR-026). One budget in one [Currency]: the default currency from Settings
 * when it is first opened, fixed after that, so stored amounts never change their meaning. The preset categories are
 * created at the same time.
 *
 * Failures are [Outcome.Failure] with an ADR-009 code, never exceptions; a missing expense or category is
 * `CommonErrorCodes.NOT_FOUND`.
 */
public interface BudgetRepository {
    public fun observeCurrency(): Flow<Currency>

    /** Every category, in the order they were created (presets first). */
    public fun observeCategories(): Flow<List<BudgetCategory>>

    /** The month's spending and expenses; follows every change. */
    public fun observeMonth(month: YearMonth): Flow<MonthSummary>

    /** `null` when there is no such expense (deleted meanwhile). */
    public fun observeExpense(id: BudgetExpenseId): Flow<BudgetExpense?>

    /** The draft's amount must be in the budget currency. */
    public suspend fun addExpense(expense: BudgetExpenseDraft): Outcome<BudgetExpenseId>

    /** Replaces everything but the id and where it came from. */
    public suspend fun updateExpense(id: BudgetExpenseId, expense: BudgetExpenseDraft): Outcome<Unit>

    /** Deleting an expense that is already gone succeeds. A deleted Split expense can be imported again. */
    public suspend fun deleteExpense(id: BudgetExpenseId): Outcome<Unit>

    /** A custom category, after the others, with the next chart color. */
    public suspend fun addCategory(name: String, monthlyLimit: Money?): Outcome<CategoryId>

    /** Sets the limit (`null`: none) and, for a custom category, the name; [name] is ignored for a preset. */
    public suspend fun updateCategory(id: CategoryId, name: String, monthlyLimit: Money?): Outcome<Unit>

    /** The ids of the Split expenses of [groupId] that are in the budget. */
    public fun observeImportedFromSplit(groupId: String): Flow<Set<String>>

    /** Every Split expense that is in the budget, of any group. */
    public fun observeSplitExpenses(): Flow<Set<SplitExpenseRef>>

    /**
     * Adds the expenses in one transaction. One that is already in the budget (same [SplitExpenseRef]) is skipped,
     * not an error: two imports at once can't add it twice. Returns how many were added.
     */
    public suspend fun importFromSplit(expenses: List<SplitImport>): Outcome<Int>

    /** The ids of the card payments that are in the budget (ADR-029). */
    public fun observeImportedFromBank(): Flow<Set<String>>

    /** Like [importFromSplit], for card payments: one already in the budget is skipped. Returns how many were added. */
    public suspend fun importFromBank(expenses: List<BankImport>): Outcome<Int>
}

/** A Split expense on its way into the budget: [draft] holds my share, already in the budget currency. */
public data class SplitImport(
    val ref: SplitExpenseRef,
    val draft: BudgetExpenseDraft,
)

/** A card payment on its way into the budget: [draft] holds what it cost, already in the budget currency. */
public data class BankImport(
    val transactionId: String,
    val draft: BudgetExpenseDraft,
)
