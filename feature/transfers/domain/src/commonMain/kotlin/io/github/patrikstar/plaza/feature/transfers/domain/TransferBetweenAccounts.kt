package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * A transfer between two of my accounts (ADR-029), in two steps so the user sees what arrives before sending:
 * [quote] converts at the server's rate when the currencies differ, and [send] moves the money at exactly that quote.
 *
 * One per transfer form: it remembers the rates, so typing an amount doesn't ask the server at every digit.
 */
public class TransferBetweenAccounts(private val repository: TransfersRepository) {

    private val rates = mutableMapOf<Pair<Currency, Currency>, ExchangeRate>()

    /**
     * What sending [amount] (in [from]'s currency) to [to] puts there. Fails with [TransfersErrorCodes.SAME_ACCOUNT],
     * [TransfersErrorCodes.CURRENCY_MISMATCH], [TransfersErrorCodes.INSUFFICIENT_FUNDS] (checked against the balance shown;
     * [send] checks again), [TransfersErrorCodes.AMOUNT_TOO_SMALL], or a network error.
     */
    public suspend fun quote(from: BankAccount, to: BankAccount, amount: Money): Outcome<TransferQuote> {
        val error = when {
            from.id == to.id -> TransfersErrorCodes.SAME_ACCOUNT
            amount.currency != from.currency || !amount.isPositive -> TransfersErrorCodes.CURRENCY_MISMATCH
            amount > from.balance -> TransfersErrorCodes.INSUFFICIENT_FUNDS
            else -> null
        }
        if (error != null) return Outcome.Failure(AppError(error))
        if (from.currency == to.currency) return Outcome.Success(TransferQuote(amount, amount, rate = null))
        return rate(from.currency, to.currency).flatMap { rate ->
            val credit = rate.convert(amount)
            if (credit.isPositive) {
                outcomeOf { TransferQuote(amount, credit, rate) }
            } else {
                Outcome.Failure(AppError(TransfersErrorCodes.AMOUNT_TOO_SMALL))
            }
        }
    }

    /**
     * Moves the money as [quote] says; sending the same [key] again changes nothing. After
     * [TransfersErrorCodes.RATE_CHANGED] the next [quote] is at the new rate.
     */
    public suspend fun send(key: TransferKey, from: AccountId, to: AccountId, quote: TransferQuote): Outcome<Unit> =
        repository.transfer(TransferRequest(key, from, to, quote))
            .onError { if (it.code == TransfersErrorCodes.RATE_CHANGED) rates.clear() }

    private suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> =
        rates[from to to]?.let { Outcome.Success(it) }
            ?: repository.rate(from, to).onSuccess { rates[from to to] = it }
}
