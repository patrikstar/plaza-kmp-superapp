package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import kotlin.time.Clock

/** Writes what comes from the other side into the database; who is writing goes to [typing]. */
internal class EventReceiver(
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val remote: ChatRemote,
    private val typing: TypingPeople,
    private val clock: Clock,
) {
    /** Never returns. */
    suspend fun run() {
        remote.events.collect { event -> ignoringFailure { receive(event) } }
    }

    /** Never returns. Nobody can say they stopped writing once the connection is gone. */
    suspend fun forgetTypingWhenDisconnected() {
        remote.isConnected.collect { isConnected -> if (!isConnected) typing.clear() }
    }

    suspend fun receive(event: ChatEvent) {
        when (event) {
            is ChatEvent.MessageReceived -> {
                typing.set(event.conversationId, event.senderId, isTyping = false)
                transactions.write {
                    dao.insertMessageIfNew(
                        ChatMessageEntity(
                            id = event.messageId,
                            conversationId = event.conversationId,
                            senderId = event.senderId,
                            text = event.text,
                            sentAt = dao.nextSentAt(event.conversationId, clock),
                            status = null,
                            isUnread = true,
                            replyToId = event.replyToId,
                            money = event.requestedAmount?.let { openRequest(it).toColumns() },
                        ),
                    )
                }
            }
            is ChatEvent.ReactionChanged -> transactions.write { receive(event) }
            is ChatEvent.MessagesRead -> dao.markMineAsRead(event.conversationId, event.messageId)
            is ChatEvent.TypingChanged -> typing.set(event.conversationId, event.senderId, event.isTyping)
        }
    }

    private suspend fun receive(event: ChatEvent.ReactionChanged) {
        val emoji = event.emoji
        // Deleted here while the reaction was on its way: nothing left to react to.
        val message = dao.message(event.messageId)?.takeUnless { it.isDeleted } ?: return
        if (emoji == null) {
            dao.deleteReaction(message.id, event.senderId)
        } else {
            dao.putReaction(ChatReactionEntity(message.id, event.senderId, emoji))
        }
    }
}

/**
 * Now, or just after the conversation's last message: two messages in one millisecond, or a clock set back, must not
 * put a new message above an older one. Call inside a write transaction.
 */
internal suspend fun ChatDao.nextSentAt(conversationId: String, clock: Clock): Long =
    maxOf(clock.now().toEpochMilliseconds(), (lastSentAt(conversationId) ?: 0) + 1)
