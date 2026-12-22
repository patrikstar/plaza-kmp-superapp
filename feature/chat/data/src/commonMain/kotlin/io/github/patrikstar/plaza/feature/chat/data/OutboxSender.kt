package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.ignoringFailure
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import io.github.patrikstar.plaza.feature.chat.database.OutgoingRow
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What an outbox entry tells the server. [key] is stored: never renamed once released. */
internal enum class OutboxKind(val key: String) {
    Message("message"),
    Edit("edit"),
    Delete("delete"),
    Reaction("reaction"),

    /** Its message is the newest one I have read. */
    Read("read"),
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
 * What can't be sent waits as long as it takes: tried again every [RETRY_DELAY], or [OFFLINE_RETRY_DELAY] while there is
 * no connection, and at once when it comes back. Only a message the server refuses becomes [MessageStatus.Failed]:
 * trying again wouldn't change its answer. Whatever else was queued for it goes with it, as the server doesn't have
 * the message.
 */
internal class OutboxSender(
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val server: ChatServer,
    private val isConnected: StateFlow<Boolean>,
    private val currentUser: CurrentUser,
) {
    /** Never returns. */
    suspend fun run() {
        while (true) {
            dao.observeOutboxSize().first { it > 0 }
            val isEmptied = ignoringFailure { sendQueued() } ?: false
            if (!isEmptied) waitToRetry()
        }
    }

    /** `false` when it stopped at something that has to wait: for the connection, or for a new sign-in. */
    suspend fun sendQueued(): Boolean {
        while (true) {
            val next = dao.nextOutgoing() ?: return true
            val action = next.toAction()
            when (val result = if (action == null) Outcome.Success(null) else server.send(action)) {
                is Outcome.Success -> accept(next, result.value)
                is Outcome.Failure -> when {
                    result.error.isTemporary() -> return false
                    // Refused because the session is over: the same user may come back for their messages.
                    currentUser.id.first() == null -> return false
                    else -> refuse(next)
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
            kind == OutboxKind.Read -> OutgoingAction.Read(conversationId, message.id, message.sentAt)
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

    private suspend fun accept(row: OutgoingRow, message: MessageResponse?) = transactions.write {
        if (row.entry.kind == OutboxKind.Message.key && message != null) dao.markSent(message.id, message.sentAt)
        dao.dequeue(row.entry.position)
    }

    private suspend fun refuse(row: OutgoingRow) = transactions.write {
        if (row.entry.kind == OutboxKind.Message.key) {
            dao.changeStatus(row.message.id, from = MessageStatus.Sending.key, to = MessageStatus.Failed.key)
            dao.dequeueAll(row.message.id)
        } else {
            dao.dequeue(row.entry.position)
        }
    }

    private suspend fun waitToRetry() {
        if (isConnected.value) {
            delay(RETRY_DELAY)
        } else {
            withTimeoutOrNull(OFFLINE_RETRY_DELAY) { isConnected.first { it } }
        }
    }

    private fun AppError.isTemporary(): Boolean = code in temporaryErrors

    internal companion object {
        val RETRY_DELAY: Duration = 2.seconds

        /** Rarely tried without a sign of life: the connection may be all that is blocked, and requests get through. */
        val OFFLINE_RETRY_DELAY: Duration = 15.seconds

        private val temporaryErrors = setOf(
            ClientErrorCodes.NO_CONNECTION,
            ClientErrorCodes.TIMEOUT,
            CommonErrorCodes.SERVER_UNAVAILABLE,
            CommonErrorCodes.RATE_LIMITED,
        )
    }
}
