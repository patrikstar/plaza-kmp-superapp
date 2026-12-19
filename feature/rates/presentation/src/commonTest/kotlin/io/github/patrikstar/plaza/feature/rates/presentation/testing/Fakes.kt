package io.github.patrikstar.plaza.feature.rates.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/** Answers from [results] per base; records every call. */
internal class FakeExchangeRatesRepository : ExchangeRatesRepository {
    val results = mutableMapOf<Currency, Outcome<RatesSnapshot>>()
    val calls = mutableListOf<Pair<Currency, Boolean>>()

    override suspend fun rates(base: Currency, forceRefresh: Boolean): Outcome<RatesSnapshot> {
        calls += base to forceRefresh
        return results[base] ?: Outcome.Failure(AppError("test.no_answer"))
    }
}

/** "UAH 484980": code and minor units, so tests don't depend on the device locale. */
internal object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String = "${money.currency.code} ${money.amountMinor}"
}
