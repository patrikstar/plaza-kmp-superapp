package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.CompletedPayment
import io.github.patrikstar.plaza.feature.banking.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.BankingPaymentEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The other side of a payment to another person (ADR-030): a pretend bank that settles each pending payment when its
 * time comes ([BankingPaymentEntity.settlesAt]). It completes the payment, or rejects it when the account is in
 * [closedAccounts], and then puts the money back with a refund line in the same transaction.
 *
 * Driven by the database, not by timers per payment: it waits for the earliest pending payment, settles everything due,
 * and the next emission brings the next one. A payment still pending after a restart settles at the first look, so
 * nothing is lost while the app is closed. Completed payments with a reference are then told to the
 * [CompletedPaymentHandler] until it accepts them.
 */
internal class SimulatedRecipientBank(
    private val dao: BankingDao,
    private val transactions: DatabaseTransactions,
    private val clock: Clock,
    private val handler: CompletedPaymentHandler,
    private val closedAccounts: Set<String>,
    private val newId: () -> String,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            dao.observeNextSettlement().collectLatest { next ->
                if (next == null) return@collectLatest
                delay((next - clock.now().toEpochMilliseconds()).coerceAtLeast(0).milliseconds)
                retryLater { settleDue() }
            }
        }
        scope.launch {
            dao.observeUndeliveredCount().collectLatest { count ->
                if (count > 0) retryLater { deliver() }
            }
        }
    }

    /** Settles every payment that is due; returns how many. */
    suspend fun settleDue(): Int = transactions.write {
        val now = clock.now().toEpochMilliseconds()
        dao.duePayments(now).count { payment -> settle(payment, now) }
    }

    /** Tells the handler about completed payments it hasn't accepted yet. */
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

    private suspend fun settle(payment: BankingPaymentEntity, now: Long): Boolean {
        val isRejected = payment.accountValue in closedAccounts
        val settled = dao.settlePayment(
            id = payment.id,
            status = if (isRejected) PaymentStatus.Rejected.key else PaymentStatus.Completed.key,
            rejection = PaymentRejection.AccountClosed.key.takeIf { isRejected },
            settledAt = now,
            needsDelivery = !isRejected && payment.reference != null,
        ) > 0
        if (settled && isRejected) {
            dao.insertTransactions(
                listOf(
                    BankingTransactionEntity(
                        id = newId(),
                        accountId = payment.accountId,
                        amountMinor = payment.amountMinor,
                        kind = TransactionKind.Refund.key,
                        title = payment.recipientName,
                        searchText = SearchText.of(payment.recipientName, payment.purpose),
                        categoryKey = null,
                        cardId = null,
                        transferId = null,
                        occurredAt = now,
                        paymentId = payment.id,
                    ),
                ),
            )
        }
        return settled
    }

    /**
     * A failure (the database busy, a handler error) waits for the next change or the next start: the work is in the
     * database, so nothing is lost, and the loop must keep running.
     */
    private suspend fun retryLater(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing to show: no screen asked for this, and the next emission tries again.
        }
    }
}
