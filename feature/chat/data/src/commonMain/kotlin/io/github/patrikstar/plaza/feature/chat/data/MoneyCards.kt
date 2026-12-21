package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentStatus
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatOutboxEntity
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import io.github.patrikstar.plaza.feature.chat.domain.PaymentReference
import kotlin.time.Clock

/**
 * Makes the money cards say what Banking says (ADR-031). Banking owns the payments; a card is found by its payment's
 * reference. Following Banking's whole list, not events, means a payment made or settled while Chat wasn't looking
 * (or right before the app was closed) still gets to its card.
 */
internal class MoneyCards(
    private val payments: ReferencedPaymentsSource,
    private val incoming: IncomingPayments,
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val clock: Clock,
) {
    /** Follows what I pay for as long as the app lives. */
    suspend fun followMyPayments() = ignoringFailure {
        payments.observePayments(PaymentReference.PREFIX).collect { payments -> ignoringFailure { show(payments) } }
    }

    /** Follows what I am paid. */
    suspend fun followReceived() = ignoringFailure {
        incoming.observeReceived(PaymentReference.PREFIX).collect { ids -> ignoringFailure { showReceived(ids) } }
    }

    suspend fun show(payments: List<ReferencedPayment>) = transactions.write {
        val byReference = payments.groupBy { PaymentReference.parse(it.reference) }
        for ((reference, all) in byReference) {
            when (reference) {
                is PaymentReference.Transfer -> showTransfer(reference, all.first())
                is PaymentReference.PaidRequest -> updateCard(reference.requestId.value, all.furthest())
                is PaymentReference.PaidToMe, null -> Unit
            }
        }
    }

    suspend fun showReceived(ids: Set<String>) = transactions.write {
        ids.map(PaymentReference::parse).filterIsInstance<PaymentReference.PaidToMe>().forEach { reference ->
            // The payer knows they paid: nothing to tell them.
            dao.updateMoneyStatus(reference.requestId.value, MoneyCardStatus.Completed.key)
        }
    }

    private suspend fun showTransfer(reference: PaymentReference.Transfer, payment: ReferencedPayment) {
        val messageId = reference.messageId.value
        val conversationId = reference.conversationId.value
        if (dao.message(messageId) == null) {
            if (!dao.hasConversation(conversationId)) return
            val card = MoneyCard(MoneyCardKind.Transfer, payment.amount, MoneyCardStatus.Pending)
            dao.insertMessages(
                listOf(
                    ChatMessageEntity(
                        id = messageId,
                        conversationId = conversationId,
                        senderId = null,
                        text = "",
                        sentAt = dao.nextSentAt(conversationId, clock),
                        status = MessageStatus.Sending.key,
                        isUnread = false,
                        money = card.toColumns(),
                    ),
                ),
            )
            enqueue(messageId, OutboxKind.Message)
        }
        updateCard(messageId, payment.status.toCardStatus())
    }

    private suspend fun updateCard(messageId: String, status: MoneyCardStatus) {
        val isChanged = dao.updateMoneyStatus(messageId, status.key) > 0
        if (isChanged && status != MoneyCardStatus.Pending) enqueue(messageId, OutboxKind.Payment)
    }

    private suspend fun enqueue(messageId: String, kind: OutboxKind) = dao.enqueue(
        ChatOutboxEntity(messageId = messageId, kind = kind.key, queuedAt = clock.now().toEpochMilliseconds()),
    )

    /** A request can be paid again after a payment came back; one that got through settles it. */
    private fun List<ReferencedPayment>.furthest(): MoneyCardStatus {
        val statuses = map { it.status }
        return when {
            ReferencedPaymentStatus.Completed in statuses -> MoneyCardStatus.Completed
            ReferencedPaymentStatus.Pending in statuses -> MoneyCardStatus.Pending
            else -> MoneyCardStatus.Rejected
        }
    }

    private fun ReferencedPaymentStatus.toCardStatus(): MoneyCardStatus = when (this) {
        ReferencedPaymentStatus.Pending -> MoneyCardStatus.Pending
        ReferencedPaymentStatus.Completed -> MoneyCardStatus.Completed
        ReferencedPaymentStatus.Rejected -> MoneyCardStatus.Rejected
    }
}
