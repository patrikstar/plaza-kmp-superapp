package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.network.ignoringFailure
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPayment
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import kotlinx.coroutines.flow.collectLatest

/**
 * Tells the [CompletedPaymentHandler] about completed payments with a reference until it accepts them (ADR-030). What is
 * still to be told is in the database, so closing the app loses nothing.
 *
 * After a new sign-in the payments come back, and every such one is told again; the handler is idempotent.
 */
internal class PaymentDelivery(
    private val dao: TransfersDao,
    private val handler: CompletedPaymentHandler,
) {
    /** Never returns. A failure waits for the next change or the next start. */
    suspend fun run() {
        dao.observeUndeliveredCount().collectLatest { count ->
            if (count > 0) ignoringFailure { deliver() }
        }
    }

    suspend fun deliver() {
        for (payment in dao.undeliveredPayments()) {
            val reference = payment.reference
            val amount = money(payment.amountMinor, payment.currencyCode)
            if (reference == null || handler.handle(CompletedPayment(payment.id, reference, amount))) {
                dao.markDelivered(payment.id)
            }
        }
    }
}
