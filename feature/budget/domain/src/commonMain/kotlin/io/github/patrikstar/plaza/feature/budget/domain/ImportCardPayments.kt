package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.common.usecase.SuspendUseCase
import io.github.patrikstar.plaza.feature.accounts.api.CardPayment
import io.github.patrikstar.plaza.feature.accounts.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Moves card payments of the last [WINDOW_DAYS] days into the budget (ADR-029), each into the category of what it
 * bought ([categoryFor]), on the day it was paid. A payment in another currency is converted at today's rate, once,
 * on import. Payments already in the budget are left out; when that leaves none, fails with
 * [BudgetErrorCodes.NOTHING_TO_IMPORT]. Returns how many were added.
 */
public class ImportCardPayments(
    private val repository: BudgetRepository,
    private val payments: CardPaymentsSource,
    private val rates: ExchangeRateSource,
    private val today: Today,
) : SuspendUseCase<Set<String>, Outcome<Int>> {

    override suspend fun invoke(params: Set<String>): Outcome<Int> {
        val window = window(today())
        val imported = repository.observeImportedFromBank().first()
        val toImport = payments.observeCardPayments(window.start, window.endInclusive).first()
            .filter { it.id in params && it.id !in imported }
        if (toImport.isEmpty()) return Outcome.Failure(AppError(BudgetErrorCodes.NOTHING_TO_IMPORT))

        val budgetCurrency = repository.observeCurrency().first()
        val categories = repository.observeCategories().first()
        return converters(toImport.mapTo(HashSet()) { it.amount.currency }, budgetCurrency)
            .flatMap { convert ->
                outcomeOf { toImport.mapNotNull { it.toImport(categories, convert) } }
            }
            .flatMap { repository.importFromBank(it) }
    }

    /** One rate per currency, asked once; any failure fails the import before anything is written. */
    private suspend fun converters(currencies: Set<Currency>, to: Currency): Outcome<(Money) -> Money> {
        val rates = mutableMapOf<Currency, (Money) -> Money>()
        for (currency in currencies) {
            if (currency == to) {
                rates[currency] = { it }
                continue
            }
            when (val rate = this.rates.rate(currency, to)) {
                is Outcome.Success -> rates[currency] = rate.value::convert
                is Outcome.Failure -> return rate
            }
        }
        return Outcome.Success { money -> rates.getValue(money.currency)(money) }
    }

    /** `null` for a payment too small to be worth a minor unit after converting. */
    private fun CardPayment.toImport(categories: List<BudgetCategory>, convert: (Money) -> Money): BankImport? {
        val amount = convert(amount).takeIf { it.isPositive } ?: return null
        val category = categories.categoryFor(categoryKey) ?: return null
        return BankImport(
            transactionId = id,
            draft = BudgetExpenseDraft(categoryId = category.id, title = merchant, amount = amount, date = date),
        )
    }

    public companion object {
        /** About a month: what a budget looks at. */
        public const val WINDOW_DAYS: Int = 30

        /** The days whose card payments can be imported: the last [WINDOW_DAYS], today included. */
        public fun window(today: LocalDate): ClosedRange<LocalDate> =
            today.minus(WINDOW_DAYS - 1, DateTimeUnit.DAY)..today
    }
}

/**
 * Where a card payment goes: the preset category of what it bought ([CardPayment.categoryKey] is a preset key), else
 * Other, else the first category; `null` only for a budget without categories.
 */
public fun List<BudgetCategory>.categoryFor(categoryKey: String?): BudgetCategory? {
    val preset = categoryKey?.let(CategoryPreset::byKey)
    return firstOrNull { preset != null && it.preset == preset }
        ?: firstOrNull { it.preset == CategoryPreset.Other }
        ?: firstOrNull()
}
