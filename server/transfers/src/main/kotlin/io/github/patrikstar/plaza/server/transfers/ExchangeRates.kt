package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.ktor.http.HttpStatusCode
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

internal fun interface ExchangeRates {
    /** Throws an [ApiException] when there is none: money is never converted at a guessed rate. */
    suspend fun rate(from: Currency, to: Currency): ExchangeRate
}

/** Central bank rates from Frankfurter, as in the app (ADR-023). They change once a day, so an hour-old one is fine. */
internal class FrankfurterRates(private val url: String, private val clock: Clock) : ExchangeRates {

    private class Known(val rate: ExchangeRate, val since: Instant)

    private val client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()
    private val known = ConcurrentHashMap<Pair<Currency, Currency>, Known>()

    override suspend fun rate(from: Currency, to: Currency): ExchangeRate {
        val now = clock.instant()
        known[from to to]?.takeIf { it.since + MAX_AGE > now }?.let { return it.rate }
        val rate = try {
            withContext(Dispatchers.IO) { load(from, to) }
        } catch (exception: IOException) {
            throw unavailable(exception)
        } catch (exception: IllegalArgumentException) {
            // Not the answer we know; SerializationException is one too.
            throw unavailable(exception)
        }
        known[from to to] = Known(rate, now)
        return rate
    }

    private fun load(from: Currency, to: Currency): ExchangeRate {
        val request = HttpRequest.newBuilder(URI("$url/v2/rates?base=${from.code}&quotes=${to.code}"))
            .timeout(TIMEOUT)
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != HttpStatusCode.OK.value) throw IOException("Status ${response.statusCode()}")
        val found = json.decodeFromString<List<RateDto>>(response.body())
            .firstOrNull { it.base == from.code && it.quote == to.code }
            ?: throw IOException("No rate from $from to $to")
        // The number exactly as sent: parsed as a decimal, never through a Double.
        return ExchangeRate.parse(from, to, found.rate.content)
    }

    private fun unavailable(cause: Exception) = ApiException(
        status = HttpStatusCode.ServiceUnavailable,
        code = ApiErrorCodes.SERVER_UNAVAILABLE,
        title = "The exchange rates don't answer",
        cause = cause,
    )

    @Serializable
    private class RateDto(val base: String, val quote: String, val rate: JsonPrimitive)

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(5)
        val MAX_AGE: Duration = Duration.ofHours(1)
        val json = Json { ignoreUnknownKeys = true }
    }
}
