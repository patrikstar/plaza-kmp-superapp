package io.github.patrikstar.plaza.feature.rates.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Rates cached in memory per base currency (ADR-023). Central banks publish once a working day, so an hour-old copy
 * is fresh enough; after a failed load the last copy is still served, marked stale. Gone when the process dies:
 * a persistent cache comes with M2.
 *
 * @param timeSource monotonic: wall-clock changes must not make the cache fresh or stale.
 */
internal class CachedExchangeRatesRepository(
    private val api: FrankfurterApi,
    private val timeSource: TimeSource,
    private val maxAge: Duration = DEFAULT_MAX_AGE,
) : ExchangeRatesRepository {

    private class Entry(val rates: List<ExchangeRate>, val loadedAt: TimeMark)

    // Immutable map in a StateFlow, written with `update` (compare-and-set): no locks, and the network call runs
    // outside any critical section, so bases load in parallel. Two calls at once may both load; that's harmless.
    private val cache = MutableStateFlow<Map<Currency, Entry>>(emptyMap())

    override suspend fun rates(base: Currency, forceRefresh: Boolean): Outcome<RatesSnapshot> {
        val cached = cache.value[base]
        if (cached != null && !forceRefresh && cached.loadedAt.elapsedNow() < maxAge) {
            return Outcome.Success(RatesSnapshot(base, cached.rates))
        }
        return when (val loaded = networkCall { api.latestRates(base) }) {
            is Outcome.Success -> {
                val entry = Entry(loaded.value, timeSource.markNow())
                cache.update { it + (base to entry) }
                Outcome.Success(RatesSnapshot(base, loaded.value))
            }
            // The latest copy, not `cached`: another call may have stored fresher rates meanwhile.
            is Outcome.Failure -> cache.value[base]
                ?.let { Outcome.Success(RatesSnapshot(base, it.rates, refreshError = loaded.error)) }
                ?: loaded
        }
    }

    private companion object {
        val DEFAULT_MAX_AGE = 1.hours
    }
}
