package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.domain.DemoConnection
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * The people I write to, until there is a server (ADR-031): someone in the conversation reads my message, writes for a
 * moment and answers with a [ScriptedReplies] line. Several messages in a row get one answer, after the last of them.
 *
 * Only timers in memory: an answer still on its way is lost when the app is closed.
 *
 * @param participants who can answer in a conversation, by its id.
 */
internal class SimulatedPeople(
    private val scope: CoroutineScope,
    private val participants: suspend (conversationId: String) -> List<String>,
    private val newId: () -> String,
    private val random: Random = Random.Default,
) : ChatRemote, DemoConnection {

    private val mutableIsOnline = MutableStateFlow(true)
    override val isOnline: StateFlow<Boolean> = mutableIsOnline.asStateFlow()
    override val isConnected: StateFlow<Boolean> get() = isOnline

    private val eventChannel = Channel<ChatEvent>(Channel.UNLIMITED)
    override val events: Flow<ChatEvent> = eventChannel.receiveAsFlow()

    // Touched only from `send`, which the outbox calls for one message at a time.
    private val deliveredIds = mutableSetOf<String>()
    private val answers = mutableMapOf<String, Job>()

    override fun setOnline(isOnline: Boolean) {
        mutableIsOnline.value = isOnline
    }

    override suspend fun send(action: OutgoingAction): Outcome<Unit> {
        delay(LATENCY)
        if (!isOnline.value) return Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        // They don't comment on my edits, deletions and reactions.
        if (action is OutgoingAction.Message && deliveredIds.add(action.messageId)) {
            answers[action.conversationId]?.cancel()
            answers[action.conversationId] = scope.launch { answer(action) }
        }
        return Outcome.Success(Unit)
    }

    private suspend fun answer(message: OutgoingAction.Message) {
        val conversationId = message.conversationId
        val people = participants(conversationId)
        val senderId = people.randomOrNull(random) ?: return
        delay(READ_DELAY)
        emit(ChatEvent.MessagesRead(conversationId, message.messageId))
        ScriptedReplies.reactionTo(message.text)?.let { emoji ->
            delay(randomDelay(MIN_THINKING, MAX_THINKING))
            emit(ChatEvent.ReactionChanged(conversationId, message.messageId, senderId, emoji))
        }
        delay(randomDelay(MIN_THINKING, MAX_THINKING))
        emit(ChatEvent.TypingChanged(conversationId, senderId, isTyping = true))
        try {
            delay(randomDelay(MIN_TYPING, MAX_TYPING))
            emit(
                ChatEvent.MessageReceived(
                    conversationId = conversationId,
                    messageId = newId(),
                    senderId = senderId,
                    text = ScriptedReplies.replyTo(message.text, random),
                    // With several people around, it helps to see what is answered.
                    replyToId = message.messageId.takeIf { people.size > 1 },
                ),
            )
        } finally {
            // Also when my next message cancels this answer. Not `emit`: a cancelled coroutine can't suspend.
            eventChannel.trySend(ChatEvent.TypingChanged(conversationId, senderId, isTyping = false))
        }
    }

    /** Offline, the other side's news waits for the connection, like my messages do. */
    private suspend fun emit(event: ChatEvent) {
        isOnline.first { it }
        eventChannel.send(event)
    }

    private fun randomDelay(from: Duration, until: Duration): Duration =
        random.nextLong(from.inWholeMilliseconds, until.inWholeMilliseconds).milliseconds

    private companion object {
        val LATENCY = 400.milliseconds
        val READ_DELAY = 900.milliseconds
        val MIN_THINKING = 400.milliseconds
        val MAX_THINKING = 1_200.milliseconds
        val MIN_TYPING = 1_200.milliseconds
        val MAX_TYPING = 3_000.milliseconds
    }
}
