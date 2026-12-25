package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.chat.contract.AddPersonRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApiErrorCodes
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReactionResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReadRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/** Conversations as in `server/chat` (ADR-035), with people who read, type and answer by themselves. */
internal class DemoChats(private val clock: Clock, private val happen: Happen) {
    private val conversations: MutableMap<String, DemoConversation> =
        demoConversations(clock.now()).associateByTo(LinkedHashMap()) { it.id }

    fun answer(request: DemoRequest): DemoAnswer {
        if (request.path.getOrNull(COLLECTION) == "people") return open(request.path.getOrNull(PERSON))
        val conversationId = request.path.getOrNull(CONVERSATION) ?: return allOrAdd(request)
        val conversation = conversations[conversationId] ?: return DemoAnswer.notFound
        return when (request.path.getOrNull(ACTION)) {
            "changes" -> {
                val changes = conversation.changesAfter(request.query["after"]?.toLong() ?: 0)
                DemoAnswer.ok(ChangesResponse.serializer(), changes)
            }
            "read" -> {
                conversation.readByMe(request.read(ReadRequest.serializer()).upTo)
                DemoAnswer.done
            }
            "messages" -> message(conversation, request)
            else -> DemoAnswer.notFound
        }
    }

    /** As on the server: money between two people is a message in their chat, from whoever sent it or asked for it. */
    fun showMoney(transfer: PersonTransferResponse) {
        val authorId = if (transfer.kind == PersonTransferKinds.SENT) transfer.payerId else transfer.receiverId
        val personId = if (transfer.payerId == DEMO_USER) transfer.receiverId else transfer.payerId
        val conversation = checkNotNull(conversationWith(personId)) { "Nobody has the id $personId" }
        conversation.addMoney(transfer.id, authorId, now())
        happen { step { conversation.changed() } }
    }

    private fun allOrAdd(request: DemoRequest): DemoAnswer {
        if (request.method == HttpMethod.Get) {
            val all = ConversationsResponse(conversations.values.map { it.toResponse() })
            return DemoAnswer.ok(ConversationsResponse.serializer(), all)
        }
        val email = request.read(AddPersonRequest.serializer()).email.trim()
        return conversations.values.firstOrNull { it.person.email?.equals(email, ignoreCase = true) == true }
            ?.let { DemoAnswer.ok(ConversationResponse.serializer(), it.toResponse()) }
            ?: DemoAnswer.problem(HttpStatusCode.NotFound, ChatApiErrorCodes.PERSON_NOT_FOUND)
    }

    private fun open(personId: String?): DemoAnswer = conversationWith(personId)
        ?.let { DemoAnswer.ok(ConversationResponse.serializer(), it.toResponse()) }
        ?: DemoAnswer.problem(HttpStatusCode.NotFound, ChatApiErrorCodes.PERSON_NOT_FOUND)

    /** `null` if nobody has this id. */
    private fun conversationWith(personId: String?): DemoConversation? =
        conversations.values.firstOrNull { it.person.id == personId }
            ?: demoPeople.firstOrNull { it.id == personId }?.let(::newDemoConversation)
                ?.also { conversations[it.id] = it }

    private fun message(conversation: DemoConversation, request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(MESSAGE) ?: return DemoAnswer.notFound
        if (request.path.getOrNull(REACTION) != null) {
            conversation.react(id, request.read(ReactionRequest.serializer()).emoji)
            return DemoAnswer.done
        }
        if (request.method == HttpMethod.Delete) {
            conversation.delete(id)
            return DemoAnswer.done
        }
        val isNew = !conversation.has(id)
        val message = conversation.put(id, request.read(MessageRequest.serializer()), now())
        if (isNew) answerLater(conversation, message)
        return DemoAnswer.ok(MessageResponse.serializer(), message)
    }

    private fun answerLater(conversation: DemoConversation, message: MessageResponse) = happen {
        delay(READING_TIME)
        step {
            conversation.readByThem(message.sentAt)
            conversation.changed()
        }
        delay(THINKING_TIME)
        step { LiveSignal.Typing(conversation.id).encode() }
        delay(TYPING_TIME)
        step {
            conversation.say(now())
            conversation.changed()
        }
    }

    private fun DemoConversation.changed(): String = LiveSignal.Changed(id, version).encode()

    private fun now() = clock.now().toEpochMilliseconds()

    private companion object {
        /** Of `/v1/chat/people/{id}/conversation`. */
        const val COLLECTION = 2
        const val PERSON = 3

        /** Of `/v1/chat/conversations/{id}/messages/{id}/reaction`. */
        const val CONVERSATION = 3
        const val ACTION = 4
        const val MESSAGE = 5
        const val REACTION = 6

        val READING_TIME = 1.seconds
        val THINKING_TIME = 700.milliseconds
        val TYPING_TIME = 2.seconds
    }
}

/**
 * One conversation and its version (ADR-035).
 *
 * @param answers what the person says to new messages, one after another, then from the beginning.
 */
internal class DemoConversation(
    val id: String,
    val person: PersonResponse,
    private val answers: List<String>,
    history: List<MessageResponse>,
    private var myReadUpTo: Long,
) {
    private val messages = LinkedHashMap<String, MessageResponse>()
    private var theirReadUpTo = history.lastOrNull()?.sentAt ?: 0
    private var answerCount = 0
    var version: Long = 0
        private set

    init {
        history.forEach { save(it) }
    }

    fun has(messageId: String): Boolean = messageId in messages

    fun toResponse() = ConversationResponse(id, person, version, myReadUpTo, theirReadUpTo)

    fun changesAfter(after: Long) = ChangesResponse(
        conversation = toResponse(),
        messages = messages.values.filter { it.version > after }.sortedBy { it.version },
        hasMore = false,
    )

    /** Mine: a new one, or another text for one that is there. */
    fun put(id: String, request: MessageRequest, now: Long): MessageResponse {
        val old = messages[id] ?: return save(
            MessageResponse(id, DEMO_USER, request.text, nextTime(now), version = 0, replyToId = request.replyToId),
        )
        return if (old.isDeleted || old.transferId != null || old.text == request.text) {
            old
        } else {
            save(old.copy(text = request.text, isEdited = true))
        }
    }

    fun say(now: Long) {
        val text = answers[answerCount % answers.size]
        save(MessageResponse("$id-answer-${answerCount++}", person.id, text, nextTime(now), version = 0))
    }

    fun addMoney(transferId: String, senderId: String, now: Long) {
        save(MessageResponse("$id-$transferId", senderId, "", nextTime(now), version = 0, transferId = transferId))
    }

    fun delete(id: String) {
        val old = messages[id]?.takeIf { it.transferId == null } ?: return
        save(old.copy(text = "", isDeleted = true, reactions = emptyList()))
    }

    fun react(id: String, emoji: String?) {
        val old = messages[id]?.takeUnless { it.isDeleted } ?: return
        val others = old.reactions.filter { it.userId != DEMO_USER }
        save(old.copy(reactions = others + listOfNotNull(emoji?.let { ReactionResponse(DEMO_USER, it) })))
    }

    fun readByMe(upTo: Long) {
        myReadUpTo = maxOf(myReadUpTo, upTo)
        version++
    }

    fun readByThem(upTo: Long) {
        theirReadUpTo = maxOf(theirReadUpTo, upTo)
        version++
    }

    private fun save(message: MessageResponse): MessageResponse {
        val saved = message.copy(version = ++version)
        messages[saved.id] = saved
        return saved
    }

    /** Different for every message: it is their order too. */
    private fun nextTime(now: Long): Long = maxOf(now, (messages.values.maxOfOrNull { it.sentAt } ?: 0) + 1)
}

/** The id of the demo's user, who `SessionStore` signs in. */
internal const val DEMO_USER = "demo"
