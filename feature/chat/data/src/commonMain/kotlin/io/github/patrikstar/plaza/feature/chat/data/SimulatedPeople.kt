package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.domain.DemoConnection
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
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
 * They also deal with money, in direct chats: pay what I ask for, thank for what arrived, and ask me for some when I
 * ask what I owe.
 *
 * Only timers in memory: an answer still on its way is lost when the app is closed, a payment they were about to make
 * included; the request then stays open.
 *
 * @param participants who can answer in a conversation, by its id.
 * @param pay puts their money on my account; `false` when it didn't get there.
 */
internal class SimulatedPeople(
    private val scope: CoroutineScope,
    private val participants: suspend (conversationId: String) -> List<String>,
    private val pay: suspend (PersonPayment) -> Boolean,
    private val newId: () -> String,
    private val random: Random = Random.Default,
) : ChatRemote, DemoConnection {

    private val mutableIsOnline = MutableStateFlow(true)
    override val isOnline: StateFlow<Boolean> = mutableIsOnline.asStateFlow()
    override val isConnected: StateFlow<Boolean> get() = isOnline

    private val eventChannel = Channel<ChatEvent>(Channel.UNLIMITED)
    override val events: Flow<ChatEvent> = eventChannel.receiveAsFlow()

    // Touched only from `send`, which the outbox calls for one message at a time.
    private val heard = mutableSetOf<String>()
    private val answers = mutableMapOf<String, Job>()

    /** What I last wrote in, by conversation: what they say about money has no words of mine to go by. */
    private val languages = mutableMapOf<String, ScriptedReplies.Language>()

    override fun setOnline(isOnline: Boolean) {
        mutableIsOnline.value = isOnline
    }

    override suspend fun send(action: OutgoingAction): Outcome<Unit> {
        delay(LATENCY)
        if (!isOnline.value) return Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        when (action) {
            is OutgoingAction.Message -> if (heard.add(action.messageId)) hear(action)
            is OutgoingAction.PaymentSettled ->
                if (heard.add("${action.messageId}:${action.isCompleted}")) scope.launch { comment(action) }
            // They don't comment on these.
            is OutgoingAction.Edit, is OutgoingAction.Delete, is OutgoingAction.React -> Unit
        }
        return Outcome.Success(Unit)
    }

    private fun hear(message: OutgoingAction.Message) {
        val money = message.money
        when {
            money == null -> {
                languages[message.conversationId] = ScriptedReplies.languageOf(message.text)
                answers[message.conversationId]?.cancel()
                answers[message.conversationId] = scope.launch { answer(message) }
            }
            // On its own, so that my next message doesn't cancel a payment.
            money.isRequest -> scope.launch { payRequest(message, money.amount) }
            // They answer once the money is there: see `comment`.
            else -> scope.launch { read(message) }
        }
    }

    private suspend fun read(message: OutgoingAction.Message) {
        delay(READ_DELAY)
        emit(ChatEvent.MessagesRead(message.conversationId, message.messageId))
    }

    private suspend fun answer(message: OutgoingAction.Message) {
        val conversationId = message.conversationId
        val people = participants(conversationId)
        val senderId = people.randomOrNull(random) ?: return
        read(message)
        ScriptedReplies.reactionTo(message.text)?.let { emoji ->
            delay(randomDelay(MIN_THINKING, MAX_THINKING))
            emit(ChatEvent.ReactionChanged(conversationId, message.messageId, senderId, emoji))
        }
        val isDirect = people.size == 1
        val requestedAmount = if (isDirect && ScriptedReplies.asksWhatIOwe(message.text)) randomDebt() else null
        write(
            conversationId = conversationId,
            senderId = senderId,
            text = if (requestedAmount == null) ScriptedReplies.replyTo(message.text, random) else "",
            // With several people around, it helps to see what is answered.
            replyToId = message.messageId.takeUnless { isDirect },
            requestedAmount = requestedAmount,
        )
    }

    private suspend fun payRequest(message: OutgoingAction.Message, amount: Money) {
        val senderId = participants(message.conversationId).singleOrNull() ?: return
        read(message)
        delay(randomDelay(MIN_PAYING, MAX_PAYING))
        isOnline.first { it }
        if (pay(PersonPayment(senderId, message.messageId, amount))) {
            write(message.conversationId, senderId, ScriptedReplies.paid(language(message.conversationId)))
        }
    }

    private suspend fun comment(settled: OutgoingAction.PaymentSettled) {
        val senderId = participants(settled.conversationId).singleOrNull() ?: return
        val language = language(settled.conversationId)
        write(
            conversationId = settled.conversationId,
            senderId = senderId,
            text = if (settled.isCompleted) ScriptedReplies.received(language) else ScriptedReplies.cameBack(language),
        )
    }

    private suspend fun write(
        conversationId: String,
        senderId: String,
        text: String,
        replyToId: String? = null,
        requestedAmount: Money? = null,
    ) {
        delay(randomDelay(MIN_THINKING, MAX_THINKING))
        emit(ChatEvent.TypingChanged(conversationId, senderId, isTyping = true))
        try {
            delay(randomDelay(MIN_TYPING, MAX_TYPING))
            emit(ChatEvent.MessageReceived(conversationId, newId(), senderId, text, replyToId, requestedAmount))
        } finally {
            // Also when my next message cancels this answer. Not `emit`: a cancelled coroutine can't suspend.
            eventChannel.trySend(ChatEvent.TypingChanged(conversationId, senderId, isTyping = false))
        }
    }

    private fun language(conversationId: String) = languages[conversationId] ?: ScriptedReplies.Language.English

    /** 150 to 900 hryvnias, in tens. */
    private fun randomDebt() = Money(random.nextLong(15, 91) * 10_00, Currency.UAH)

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
        val MIN_PAYING = 1_500.milliseconds
        val MAX_PAYING = 3_500.milliseconds
        val MIN_TYPING = 1_200.milliseconds
        val MAX_TYPING = 3_000.milliseconds
    }
}

/** [senderId] pays what I asked for in the message [requestId]. */
internal data class PersonPayment(val senderId: String, val requestId: String, val amount: Money)
