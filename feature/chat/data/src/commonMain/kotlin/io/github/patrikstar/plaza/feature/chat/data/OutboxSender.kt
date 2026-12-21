package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import io.github.patrikstar.plaza.feature.chat.database.OutgoingRow
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What an outbox entry tells the other side. [key] is stored: never renamed once released. */
internal enum class OutboxKind(val key: String) {
    Message("message"),
    Edit("edit"),
    Delete("delete"),
    Reaction("reaction"),
    Payment("payment"),
    ;

    companion object {
        fun byKey(key: String): OutboxKind? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Sends what is queued one at a time, in the order it was done (ADR-031). The queue is in the database, so
 * a message written offline goes out after a restart too.
 *
 * While the other side can't be reached the queue is tried every [RETRY_DELAY], and at once when the connection comes
 * back. A message that can't be sent for [GIVE_UP_AFTER] becomes [MessageStatus.Failed], and so does one the other side
 * refuses: trying again wouldn't change its answer. Whatever else was queued for such a message goes with it, as the other
 * side doesn't have the message. Money, an edit, a deletion or a reaction waits as long as it takes.
 */
internal class OutboxSender(
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val remote: ChatRemote,
    private val clock: Clock,
) {
    /** Never returns. */
    suspend fun run() {
        while (true) {
            dao.observeOutboxSize().first { it > 0 }
            val isEmptied = ignoringFailure { sendQueued() } ?: false
            if (!isEmptied) waitToRetry()
        }
    }

    /** `false` when it stopped at a message that has to wait for the connection. */
    suspend fun sendQueued(): Boolean {
        while (true) {
            val next = dao.nextOutgoing() ?: return true
            val action = next.toAction()
            when (val result = if (action == null) Outcome.Success(Unit) else remote.send(action)) {
                is Outcome.Success -> accept(next)
                is Outcome.Failure -> if (result.error.isTemporary()) {
                    giveUpOnOld()
                    return false
                } else {
                    refuse(next)
                }
            }
        }
    }

    /** `null` when there is nothing left to tell: for a deleted message only its deletion matters. */
    private suspend fun OutgoingRow.toAction(): OutgoingAction? {
        val kind = checkNotNull(OutboxKind.byKey(entry.kind)) { "Outbox entry ${entry.position}: kind '${entry.kind}'" }
        val conversationId = message.conversationId
        return when {
            kind == OutboxKind.Delete -> OutgoingAction.Delete(conversationId, message.id)
            message.isDeleted -> null
            kind == OutboxKind.Message ->
                OutgoingAction.Message(conversationId, message.id, message.text, message.replyToId, message.sentMoney())
            kind == OutboxKind.Edit -> OutgoingAction.Edit(conversationId, message.id, message.text)
            kind == OutboxKind.Payment -> when (message.money?.status) {
                MoneyCardStatus.Completed.key ->
                    OutgoingAction.PaymentSettled(conversationId, message.id, isCompleted = true)
                MoneyCardStatus.Rejected.key ->
                    OutgoingAction.PaymentSettled(conversationId, message.id, isCompleted = false)
                // Being paid again already: that payment will have its own news.
                else -> null
            }
            else -> OutgoingAction.React(conversationId, message.id, dao.reaction(message.id, ChatReactionEntity.ME))
        }
    }

    private fun ChatMessageEntity.sentMoney(): SentMoney? =
        money?.let { SentMoney(it.amount(), isRequest = it.kind == MoneyCardKind.Request.key) }

    private suspend fun giveUpOnOld() = transactions.write {
        val queuedUntil = (clock.now() - GIVE_UP_AFTER).toEpochMilliseconds()
        dao.messagesQueuedUntil(OutboxKind.Message.key, queuedUntil).forEach { fail(it) }
    }

    private suspend fun accept(row: OutgoingRow) = transactions.write {
        if (row.entry.kind == OutboxKind.Message.key) {
            // Only from "sending": the reader may have been faster than the answer to this send.
            dao.changeStatus(row.message.id, from = MessageStatus.Sending.key, to = MessageStatus.Sent.key)
        }
        dao.dequeue(row.entry.position)
    }

    private suspend fun refuse(row: OutgoingRow) = transactions.write {
        if (row.entry.kind == OutboxKind.Message.key) fail(row.message.id) else dao.dequeue(row.entry.position)
    }

    private suspend fun fail(messageId: String) {
        dao.changeStatus(messageId, from = MessageStatus.Sending.key, to = MessageStatus.Failed.key)
        dao.dequeueAll(messageId)
    }

    private suspend fun waitToRetry() {
        if (remote.isConnected.value) {
            delay(RETRY_DELAY)
        } else {
            withTimeoutOrNull(RETRY_DELAY) { remote.isConnected.first { it } }
        }
    }

    private fun AppError.isTemporary(): Boolean = code in temporaryErrors

    internal companion object {
        val RETRY_DELAY: Duration = 2.seconds
        val GIVE_UP_AFTER: Duration = 15.seconds

        private val temporaryErrors = setOf(
            ClientErrorCodes.NO_CONNECTION,
            ClientErrorCodes.TIMEOUT,
            CommonErrorCodes.SERVER_UNAVAILABLE,
            CommonErrorCodes.RATE_LIMITED,
        )
    }
}
