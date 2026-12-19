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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    private val cache = mutableMapOf<Currency, Entry>()

    // One load per base at a time: a second screen asking meanwhile gets the first one's result from the cache.
    private val mutex = Mutex()

    override suspend fun rates(base: Currency, forceRefresh: Boolean): Outcome<RatesSnapshot> = mutex.withLock {
        val cached = cache[base]
        if (cached != null && !forceRefresh && cached.loadedAt.elapsedNow() < maxAge) {
            return@withLock Outcome.Success(RatesSnapshot(base, cached.rates))
        }
        when (val loaded = networkCall { api.latestRates(base) }) {
            is Outcome.Success -> {
                cache[base] = Entry(loaded.value, timeSource.markNow())
                Outcome.Success(RatesSnapshot(base, loaded.value))
            }
            is Outcome.Failure -> if (cached != null) {
                Outcome.Success(RatesSnapshot(base, cached.rates, isStale = true))
            } else {
                loaded
            }
        }
    }

    private companion object {
        val DEFAULT_MAX_AGE = 1.hours
    }
}
