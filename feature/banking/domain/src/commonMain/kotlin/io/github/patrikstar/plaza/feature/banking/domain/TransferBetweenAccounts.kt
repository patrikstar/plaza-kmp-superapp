package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * A transfer between two of my accounts (ADR-029), in two steps so the user sees what arrives before sending:
 * [quote] converts at today's rate when the currencies differ, and [send] moves the money at exactly that quote.
 */
public class TransferBetweenAccounts(
    private val repository: BankingRepository,
    private val rates: ExchangeRateSource,
) {
    /**
     * What sending [amount] (in [from]'s currency) to [to] puts there. Fails with [BankingErrorCodes.SAME_ACCOUNT],
     * [BankingErrorCodes.CURRENCY_MISMATCH], [BankingErrorCodes.INSUFFICIENT_FUNDS] (checked against the balance shown;
     * [send] checks again), [BankingErrorCodes.AMOUNT_TOO_SMALL], or a rates error.
     */
    public suspend fun quote(from: BankAccount, to: BankAccount, amount: Money): Outcome<TransferQuote> {
        val error = when {
            from.id == to.id -> BankingErrorCodes.SAME_ACCOUNT
            amount.currency != from.currency || !amount.isPositive -> BankingErrorCodes.CURRENCY_MISMATCH
            amount > from.balance -> BankingErrorCodes.INSUFFICIENT_FUNDS
            else -> null
        }
        if (error != null) return Outcome.Failure(AppError(error))
        if (from.currency == to.currency) return Outcome.Success(TransferQuote(amount, amount, rate = null))
        return rates.rate(from.currency, to.currency).flatMap { rate ->
            val credit = rate.convert(amount)
            if (credit.isPositive) {
                outcomeOf { TransferQuote(amount, credit, rate) }
            } else {
                Outcome.Failure(AppError(BankingErrorCodes.AMOUNT_TOO_SMALL))
            }
        }
    }

    /** Moves the money as [quote] says; sending the same [key] again changes nothing. */
    public suspend fun send(key: TransferKey, from: AccountId, to: AccountId, quote: TransferQuote): Outcome<Unit> =
        repository.transfer(TransferRequest(key, from, to, quote))
}
