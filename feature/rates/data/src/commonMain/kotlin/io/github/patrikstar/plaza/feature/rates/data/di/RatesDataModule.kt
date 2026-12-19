package io.github.patrikstar.plaza.feature.rates.data.di

import io.github.patrikstar.plaza.feature.rates.data.CachedExchangeRatesRepository
import io.github.patrikstar.plaza.feature.rates.data.FrankfurterApi
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import kotlin.time.TimeSource
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** Needs `HttpClient` from `networkModule` (core:network); the assemblers' graph includes both. */
public val ratesDataModule: Module = module {
    single<FrankfurterApi>()
    single<ExchangeRatesRepository> { create(::cachedExchangeRatesRepository) }
}

private fun cachedExchangeRatesRepository(api: FrankfurterApi): ExchangeRatesRepository =
    CachedExchangeRatesRepository(api, TimeSource.Monotonic)
