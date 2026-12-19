package io.github.patrikstar.plaza.feature.rates.data

import io.github.patrikstar.plaza.feature.rates.domain.RatesCurrencies
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonPrimitive

/**
 * Frankfurter, a free exchange-rate API with no key (ADR-023): `GET /v2/rates?base=EUR&quotes=USD,UAH` returns one
 * `{date, base, quote, rate}` object per quote. Throws on any failure; the repository maps it with `networkCall`.
 */
internal class FrankfurterApi(private val client: HttpClient) {

    suspend fun latestRates(base: Currency): List<ExchangeRate> {
        val quotes = RatesCurrencies.all.filter { it != base }
        val response: List<RateDto> = client.get("$BASE_URL/v2/rates") {
            parameter("base", base.code)
            parameter("quotes", quotes.joinToString(",") { it.code })
        }.body()
        // The API sorts by code; the app shows the most used currencies first.
        return response.mapNotNull { it.toRate(base) }.sortedBy { RatesCurrencies.all.indexOf(it.to) }
    }

    private fun RateDto.toRate(base: Currency): ExchangeRate? {
        if (this.base != base.code) throw SerializationException("Asked for ${base.code}, got ${this.base}")
        // A quote we didn't ask for (the API grew): skip it rather than fail the whole list.
        val to = RatesCurrencies.byCode(quote) ?: return null
        // `content` is the number exactly as sent ("48.498"): parsed as a decimal, never through a Double.
        return try {
            ExchangeRate.parse(base, to, rate.content)
        } catch (invalid: IllegalArgumentException) {
            throw SerializationException("Bad rate for $quote: ${rate.content}", invalid)
        }
    }

    private companion object {
        const val BASE_URL = "https://api.frankfurter.dev"
    }
}

@Serializable
internal class RateDto(
    val base: String,
    val quote: String,
    val rate: JsonPrimitive,
)
