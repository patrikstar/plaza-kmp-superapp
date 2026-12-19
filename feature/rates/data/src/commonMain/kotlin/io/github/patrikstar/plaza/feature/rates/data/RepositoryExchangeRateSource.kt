package io.github.patrikstar.plaza.feature.rates.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate

/** One rate out of the cached snapshot for [from], so other mini-apps share the rates screen's cache (ADR-023). */
internal class RepositoryExchangeRateSource(private val repository: ExchangeRatesRepository) : ExchangeRateSource {
    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> =
        repository.rates(from).flatMap { snapshot ->
            snapshot.rates.firstOrNull { it.to == to }
                ?.let { Outcome.Success(it) }
                ?: Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        }
}
