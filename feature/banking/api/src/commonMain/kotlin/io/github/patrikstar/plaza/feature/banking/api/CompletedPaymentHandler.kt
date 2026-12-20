package io.github.patrikstar.plaza.feature.banking.api

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Told when a payment to another person that carries a reference completes (ADR-030): how another mini-app learns that
 * what it asked Banking to pay is paid (a Split debt). Banking doesn't read the reference; the app graph implements
 * this and routes it.
 *
 * Called at least once per payment: again after a restart until it returns `true`, so it must be idempotent by
 * [CompletedPayment.paymentId]. A rejected payment is never reported.
 */
public fun interface CompletedPaymentHandler {
    /** `true` when handled, or when there is nothing to do; `false` to be called again later. */
    public suspend fun handle(payment: CompletedPayment): Boolean
}

/** [amount] in the currency it was paid in. */
public data class CompletedPayment(
    val paymentId: String,
    val reference: String,
    val amount: Money,
)
