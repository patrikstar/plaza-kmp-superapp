package io.github.patrikstar.plaza.feature.rates.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.plazaHttpClient
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.io.IOException

class CachedExchangeRatesRepositoryTest {

    private val timeSource = TestTimeSource()
    private var requests = mutableListOf<String>()
    private var response: () -> String = { RATES_JSON }
    private var failWith: Throwable? = null
    private var eurGate: CompletableDeferred<Unit>? = null

    private val engine = MockEngine { request ->
        requests += request.url.toString()
        failWith?.let { throw it }
        if ("base=EUR" in request.url.toString()) eurGate?.await()
        respond(response(), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }
    private val repository = CachedExchangeRatesRepository(FrankfurterApi(plazaHttpClient(engine)), timeSource)

    @Test
    fun asksForTheSupportedQuotesAndParsesDecimals() = runTest {
        val outcome = repository.rates(Currency.EUR)

        val url = requests.single()
        assertTrue(url.startsWith("https://api.frankfurter.dev/v2/rates?base=EUR&quotes=USD%2CUAH%2CGBP"), url)
        assertEquals(
            Outcome.Success(
                RatesSnapshot(
                    base = Currency.EUR,
                    rates = listOf(
                        ExchangeRate(Currency.EUR, Currency.USD, 1071, 3),
                        ExchangeRate(Currency.EUR, Currency.UAH, 48498, 3),
                    ),
                ),
            ),
            outcome,
        )
    }

    @Test
    fun freshCacheIsServedWithoutARequest() = runTest {
        repository.rates(Currency.EUR)
        timeSource += 59.minutes

        repository.rates(Currency.EUR)

        assertEquals(1, requests.size)
    }

    @Test
    fun expiredCacheAndForcedRefreshLoadAgain() = runTest {
        repository.rates(Currency.EUR)
        timeSource += 61.minutes
        repository.rates(Currency.EUR)
        repository.rates(Currency.EUR, forceRefresh = true)

        assertEquals(3, requests.size)
    }

    @Test
    fun eachBaseHasItsOwnCache() = runTest {
        repository.rates(Currency.EUR)
        response = { """[{"date":"2026-12-19","base":"USD","quote":"EUR","rate":0.9337}]""" }

        val usd = repository.rates(Currency.USD)

        assertEquals(2, requests.size)
        assertEquals(listOf(ExchangeRate(Currency.USD, Currency.EUR, 9337, 4)), (usd as Outcome.Success).value.rates)
    }

    @Test
    fun aSlowLoadDoesNotBlockAnotherBase() = runTest {
        eurGate = CompletableDeferred()
        val eur = async { repository.rates(Currency.EUR) }
        yield() // lets the EUR load start and stop at the gate
        response = { """[{"date":"2026-12-19","base":"USD","quote":"EUR","rate":0.9337}]""" }

        val usd = repository.rates(Currency.USD)

        assertTrue(usd is Outcome.Success)
        assertFalse(eur.isCompleted)
        response = { RATES_JSON }
        eurGate?.complete(Unit)
        assertTrue(eur.await() is Outcome.Success)
    }

    @Test
    fun failedRefreshServesLastRatesAsStale() = runTest {
        val first = (repository.rates(Currency.EUR) as Outcome.Success).value
        failWith = IOException("Connection refused")

        val outcome = repository.rates(Currency.EUR, forceRefresh = true)

        assertEquals(Outcome.Success(first.copy(refreshError = AppError(CommonErrorCodes.SERVER_UNAVAILABLE))), outcome)
    }

    @Test
    fun failureWithoutCacheIsAnError() = runTest {
        failWith = IOException("Connection refused")

        val outcome = repository.rates(Currency.EUR)

        assertEquals(CommonErrorCodes.SERVER_UNAVAILABLE, (outcome as Outcome.Failure).error.code)
    }

    @Test
    fun unknownQuoteIsSkippedAndABadRateIsMalformed() = runTest {
        response = {
            """[{"date":"2026-12-19","base":"EUR","quote":"BTC","rate":0.00001},
                {"date":"2026-12-19","base":"EUR","quote":"USD","rate":1.071}]"""
        }
        val skipped = repository.rates(Currency.EUR) as Outcome.Success
        assertEquals(listOf(Currency.USD), skipped.value.rates.map { it.to })

        response = { """[{"date":"2026-12-19","base":"EUR","quote":"USD","rate":-1}]""" }
        val malformed = repository.rates(Currency.EUR, forceRefresh = true)
        // A cache exists, so the malformed refresh falls back to it.
        assertEquals(true, (malformed as Outcome.Success).value.isStale)
    }

    private companion object {
        // Sorted by code, as the API sends it; the repository orders by RatesCurrencies (USD first).
        const val RATES_JSON = """[
            {"date":"2026-12-20","base":"EUR","quote":"UAH","rate":48.498},
            {"date":"2026-12-19","base":"EUR","quote":"USD","rate":1.071}
        ]"""
    }
}
