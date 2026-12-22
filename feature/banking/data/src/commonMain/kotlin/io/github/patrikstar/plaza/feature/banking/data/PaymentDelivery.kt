package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.network.ignoringFailure
import io.github.patrikstar.plaza.feature.banking.api.CompletedPayment
import io.github.patrikstar.plaza.feature.banking.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.collectLatest

/**
 * Tells the [CompletedPaymentHandler] about completed payments with a reference until it accepts them (ADR-030). What is
 * still to be told is in the database, so closing the app loses nothing.
 *
 * After a new sign-in the history comes back, and with it every such payment is told again; the handler is idempotent.
 */
internal class PaymentDelivery(
    private val dao: BankingDao,
    private val handler: CompletedPaymentHandler,
) {
    /** Never returns. A failure waits for the next change or the next start. */
    suspend fun run() {
        dao.observeUndeliveredCount().collectLatest { count ->
            if (count > 0) ignoringFailure { deliver() }
        }
    }

    suspend fun deliver() {
        for (row in dao.undeliveredPayments()) {
            val payment = row.payment
            val reference = payment.reference
            val amount = Money(payment.amountMinor, Currency(row.currencyCode, row.currencyFractionDigits))
            if (reference == null || handler.handle(CompletedPayment(payment.id, reference, amount))) {
                dao.markDelivered(payment.id)
            }
        }
    }
}
