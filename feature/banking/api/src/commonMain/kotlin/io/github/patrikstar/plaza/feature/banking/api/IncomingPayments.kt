package io.github.patrikstar.plaza.feature.banking.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * Money from other people (ADR-031). Until there is a server, whoever simulates a person pays through this: Chat, when
 * someone answers my request for money.
 */
public interface IncomingPayments {
    /**
     * Puts the money on my first account in its currency. The same [IncomingPayment.id] again changes nothing. `false`
     * when it wasn't received: no account in that currency, or a storage error.
     */
    public suspend fun receive(payment: IncomingPayment): Boolean

    /** Ids of the received payments that start with [idPrefix]. */
    public fun observeReceived(idPrefix: String): Flow<Set<String>>
}

/** @property id chosen by the payer's side; unique among all of Banking's transactions. */
public data class IncomingPayment(
    val id: String,
    val senderName: String,
    val amount: Money,
) {
    init {
        require(amount.isPositive) { "A payment is positive, was $amount" }
    }
}
