package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.common.usecase.SuspendUseCase
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.split.api.SplitExpenseShare
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.first

/**
 * Moves my share of Split expenses into the budget (ADR-026): what I paid for myself, not what the group paid.
 * A group in another currency is converted at today's rate, once, on import: the budget keeps what it cost then.
 * Expenses already in the budget are left out; when that leaves none, fails with
 * [BudgetErrorCodes.NOTHING_TO_IMPORT]. Returns how many were added.
 */
public class ImportSplitExpenses(
    private val repository: BudgetRepository,
    private val split: SplitExpensesSource,
    private val rates: ExchangeRateSource,
    private val today: Today,
) : SuspendUseCase<ImportSplitExpenses.Params, Outcome<Int>> {

    public data class Params(
        val groupId: String,
        val expenseIds: Set<String>,
        val categoryId: CategoryId,
    )

    override suspend fun invoke(params: Params): Outcome<Int> {
        val group = split.observeMyShares(params.groupId).first()
            ?: return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        val imported = repository.observeImportedFromSplit(params.groupId).first()
        val toImport = group.shares.filter { it.expenseId in params.expenseIds && it.expenseId !in imported }
        if (toImport.isEmpty()) return Outcome.Failure(AppError(BudgetErrorCodes.NOTHING_TO_IMPORT))

        val budgetCurrency = repository.observeCurrency().first()
        return converter(from = group.group.currency, to = budgetCurrency)
            .flatMap { convert -> outcomeOf { toImport.mapNotNull { it.toImport(params, convert) } } }
            .flatMap { repository.importFromSplit(it) }
    }

    private suspend fun converter(from: Currency, to: Currency): Outcome<(Money) -> Money> =
        if (from == to) Outcome.Success { it } else rates.rate(from, to).map { rate -> rate::convert }

    /** `null` for a share too small to be worth a minor unit after converting. */
    private fun SplitExpenseShare.toImport(params: Params, convert: (Money) -> Money): SplitImport? {
        val amount = convert(myShare).takeIf { it.isPositive } ?: return null
        return SplitImport(
            ref = SplitExpenseRef(params.groupId, expenseId),
            draft = BudgetExpenseDraft(categoryId = params.categoryId, title = title, amount = amount, date = today()),
        )
    }
}
