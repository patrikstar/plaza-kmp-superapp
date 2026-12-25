package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * The idempotency key of a transfer: made once when the transfer form opens, so a double tap or a retry after a lost
 * answer can't move the money twice (ADR-029).
 */
public data class TransferKey(val value: String) {
    init {
        require(value.isNotBlank()) { "An idempotency key can't be blank" }
    }
}

/**
 * What a transfer will do: take [debit] from the source account and put [credit] on the target one. In one currency
 * they are equal and [rate] is `null`; otherwise [credit] is [debit] converted at [rate] (half-even).
 */
public data class TransferQuote(
    val debit: Money,
    val credit: Money,
    val rate: ExchangeRate?,
) {
    init {
        require(debit.isPositive && credit.isPositive) { "A transfer moves a positive amount: $debit -> $credit" }
        if (rate == null) {
            require(debit == credit) { "Without a rate both sides are equal: $debit -> $credit" }
        } else {
            require(rate.from == debit.currency && rate.to == credit.currency) { "The rate $rate doesn't fit" }
            require(rate.convert(debit) == credit) { "$credit isn't $debit at $rate" }
        }
    }
}

/** A transfer to send. */
public data class TransferRequest(
    val key: TransferKey,
    val from: AccountId,
    val to: AccountId,
    val quote: TransferQuote,
)

/**
 * Money to ask another user for. [key] is its idempotency key and becomes its `TransferId`.
 *
 * @property amount in a currency I have an account in: the money arrives there.
 */
public data class MoneyRequest(
    val key: TransferKey,
    val payerId: String,
    val amount: Money,
) {
    init {
        require(amount.isPositive) { "A request is for a positive amount, was $amount" }
    }
}
