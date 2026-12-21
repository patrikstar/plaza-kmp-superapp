package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sends the queued messages one at a time, in the order they were written (ADR-031). The queue is in the database, so
 * a message written offline goes out after a restart too.
 *
 * While the other side can't be reached the queue is tried every [RETRY_DELAY], and at once when the connection comes
 * back. A message that can't be sent for [GIVE_UP_AFTER] becomes [MessageStatus.Failed], and so does one the other side
 * refuses: trying again wouldn't change its answer.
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
            val message = dao.nextOutgoing() ?: return true
            when (val result = remote.send(OutgoingMessage(message.id, message.conversationId, message.text))) {
                is Outcome.Success -> finish(message.id, MessageStatus.Sent)
                is Outcome.Failure -> if (result.error.isTemporary()) {
                    giveUpOnOld()
                    return false
                } else {
                    finish(message.id, MessageStatus.Failed)
                }
            }
        }
    }

    private suspend fun giveUpOnOld() = transactions.write {
        val queuedUntil = (clock.now() - GIVE_UP_AFTER).toEpochMilliseconds()
        dao.outgoingQueuedUntil(queuedUntil).forEach { finish(it, MessageStatus.Failed) }
    }

    /** Only from "sending": the reader may have been faster than the answer to this send. */
    private suspend fun finish(messageId: String, status: MessageStatus) = transactions.write {
        dao.changeStatus(messageId, from = MessageStatus.Sending.key, to = status.key)
        dao.dequeue(messageId)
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
