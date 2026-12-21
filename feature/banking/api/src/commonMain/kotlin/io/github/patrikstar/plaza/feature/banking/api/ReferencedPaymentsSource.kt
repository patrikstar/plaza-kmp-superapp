package io.github.patrikstar.plaza.feature.banking.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * Payments to other people made for another mini-app, with their status (ADR-031): how Chat shows a payment on its
 * card. Unlike [CompletedPaymentHandler] it also tells about payments on their way and rejected ones, and it can be
 * read again at any time, so there is nothing to deliver.
 */
public fun interface ReferencedPaymentsSource {
    /** Every payment whose reference starts with [referencePrefix], in the order they were sent. */
    public fun observePayments(referencePrefix: String): Flow<List<ReferencedPayment>>
}

/** @property reference what the mini-app gave Banking with the payment; Banking doesn't read it. */
public data class ReferencedPayment(
    val id: String,
    val reference: String,
    val amount: Money,
    val status: ReferencedPaymentStatus,
)

public enum class ReferencedPaymentStatus {
    Pending,
    Completed,

    /** Rejected by the recipient's bank; the money is back on the account. */
    Rejected,
}
