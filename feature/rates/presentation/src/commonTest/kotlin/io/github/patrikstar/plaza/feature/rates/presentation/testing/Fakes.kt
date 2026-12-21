package io.github.patrikstar.plaza.feature.rates.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.MutableStateFlow

/** Answers from [results] per base; records every call. */
internal class FakeExchangeRatesRepository : ExchangeRatesRepository {
    val results = mutableMapOf<Currency, Outcome<RatesSnapshot>>()
    val calls = mutableListOf<Pair<Currency, Boolean>>()

    override suspend fun rates(base: Currency, forceRefresh: Boolean): Outcome<RatesSnapshot> {
        calls += base to forceRefresh
        return results[base] ?: Outcome.Failure(AppError("test.no_answer"))
    }
}

/** Settings as the test sets them; defaults until then. */
internal class FakeAppSettingsSource : AppSettingsSource {
    override val settings = MutableStateFlow(AppSettings())
}
