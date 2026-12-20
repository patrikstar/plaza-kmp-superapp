package io.github.patrikstar.plaza.feature.banking.domain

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

/** A transfer as the repository stores it. */
public data class TransferRequest(
    val key: TransferKey,
    val from: AccountId,
    val to: AccountId,
    val quote: TransferQuote,
)
