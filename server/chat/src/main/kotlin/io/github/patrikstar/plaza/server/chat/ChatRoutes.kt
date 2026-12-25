package io.github.patrikstar.plaza.server.chat

import io.github.patrikstar.plaza.feature.chat.contract.AddPersonRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChatApi
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReadRequest
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.signedInUser
import io.github.patrikstar.plaza.shared.contract.LiveApi
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.resources.delete
import io.ktor.server.resources.get
import io.ktor.server.resources.post
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

internal fun Route.chatRoutes(chat: ChatService, live: LiveConnections) {
    authenticate(ACCESS_TOKEN) {
        get<ChatApi.Conversations> { call.respond(chat.conversations(call.signedInUser().id)) }
        rateLimit(ADD_PERSON_LIMIT) {
            post<ChatApi.Conversations> {
                call.respond(chat.addPerson(call.signedInUser().id, call.receive<AddPersonRequest>().email))
            }
            post<ChatApi.PersonConversation> {
                call.respond(chat.openConversation(call.signedInUser().id, it.id))
            }
        }
        get<ChatApi.Conversation.Changes> {
            call.respond(chat.changes(call.signedInUser().id, it.parent.id, it.after))
        }
        put<ChatApi.Conversation.Read> {
            chat.markRead(call.signedInUser().id, it.parent.id, call.receive<ReadRequest>().upTo)
            call.respond(HttpStatusCode.NoContent)
        }
        put<ChatApi.Conversation.Message> {
            val request = call.receive<MessageRequest>()
            call.respond(chat.putMessage(call.signedInUser().id, it.parent.id, it.messageId, request))
        }
        delete<ChatApi.Conversation.Message> {
            chat.deleteMessage(call.signedInUser().id, it.parent.id, it.messageId)
            call.respond(HttpStatusCode.NoContent)
        }
        put<ChatApi.Conversation.Message.Reaction> {
            val emoji = call.receive<ReactionRequest>().emoji
            chat.react(call.signedInUser().id, it.parent.parent.id, it.parent.messageId, emoji)
            call.respond(HttpStatusCode.NoContent)
        }
        liveRoute(chat, live)
    }
}

private fun Route.liveRoute(chat: ChatService, live: LiveConnections) = webSocket(LiveApi.PATH) {
    val userId = call.signedInUser().id
    live.connect(userId) { signals ->
        val receiving = launch {
            for (frame in incoming) {
                val signal = (frame as? Frame.Text)?.let { LiveSignal.decode(it.readText()) }
                if (signal is LiveSignal.Typing) chat.typing(userId, signal.conversationId)
            }
            // The app is gone: ends the loop below.
            signals.cancel()
        }
        send(Frame.Text(LiveSignal.Connected.encode()))
        for (signal in signals) send(Frame.Text(signal))
        receiving.cancelAndJoin()
    }
}

/** Adding someone tells whether an email has an account: nobody may go through a list of them (ADR-035). */
fun RateLimitConfig.chatLimit() {
    register(ADD_PERSON_LIMIT) {
        rateLimiter(limit = PEOPLE_PER_PERIOD, refillPeriod = PERIOD)
        requestKey { call -> call.signedInUser().id }
    }
}

private val ADD_PERSON_LIMIT = RateLimitName("chat-add-person")
private const val PEOPLE_PER_PERIOD = 20
private val PERIOD = 10.minutes
