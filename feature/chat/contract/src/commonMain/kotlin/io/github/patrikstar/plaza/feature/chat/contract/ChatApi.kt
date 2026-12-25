package io.github.patrikstar.plaza.feature.chat.contract

import io.ktor.resources.Resource

/**
 * Chats between two accounts (ADR-035); every route needs an access token. A conversation that isn't the caller's
 * doesn't exist for them: 404.
 *
 * Every change to a conversation gives it the next `version`. An app keeps the version it has seen and asks only for
 * what came after it ([Conversation.Changes]); a [LiveSignal] tells it when to ask.
 */
@Resource("/v1/chat")
public class ChatApi {

    /**
     * `GET` → [ConversationsResponse]: all of mine. `POST` [AddPersonRequest] → [ConversationResponse]: the conversation
     * with the account of that email, the same one every time.
     */
    @Resource("conversations")
    public class Conversations(public val parent: ChatApi = ChatApi())

    /**
     * `POST` → [ConversationResponse]: the conversation with the person whose user id is [id], for someone who met them
     * elsewhere in Plaza (ADR-050); the same one every time, and the same limit as for adding by email.
     */
    @Resource("people/{id}/conversation")
    public class PersonConversation(public val id: String, public val parent: ChatApi = ChatApi())

    @Resource("conversations/{id}")
    public class Conversation(public val id: String, public val parent: ChatApi = ChatApi()) {

        /** `GET` → [ChangesResponse]: messages changed after version [after], in the order they changed. */
        @Resource("changes")
        public class Changes(public val parent: Conversation, public val after: Long)

        /** `PUT` [ReadRequest] → 204. */
        @Resource("read")
        public class Read(public val parent: Conversation)

        /**
         * `PUT` [MessageRequest] → [MessageResponse]: sends my message, or changes the text of one I sent. The app makes
         * the id (a UUID), so sending again after a lost answer adds nothing. `DELETE` → 204, for everyone.
         */
        @Resource("messages/{messageId}")
        public class Message(public val parent: Conversation, public val messageId: String) {

            /** `PUT` [ReactionRequest] → 204: my only reaction to the message from now on. */
            @Resource("reaction")
            public class Reaction(public val parent: Message)
        }
    }
}

/** Error codes of [ChatApi] (the ADR-009 catalog). */
public object ChatApiErrorCodes {
    /** 404: no account has this email, or this id. */
    public const val PERSON_NOT_FOUND: String = "chat.person.not_found"

    /** 409: it's the caller. */
    public const val PERSON_IS_ME: String = "chat.person.is_me"
}

/** What the server accepts. */
public object ChatRules {
    /** Of a Kotlin string, after trimming. */
    public const val MAX_TEXT_LENGTH: Int = 2_000

    /** One emoji can be a long sequence: a family, a flag. */
    public const val MAX_EMOJI_LENGTH: Int = 32
}
