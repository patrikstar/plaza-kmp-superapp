package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate

/** What the bank converts money at; `server:transfers` implements it. */
fun interface ExchangeRates {
    /** Throws an [ApiException] when there is none: money is never converted at a guessed rate. */
    suspend fun rate(from: Currency, to: Currency): ExchangeRate
}
