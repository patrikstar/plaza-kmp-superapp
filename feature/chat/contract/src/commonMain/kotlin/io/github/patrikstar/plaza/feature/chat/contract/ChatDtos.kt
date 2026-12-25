package io.github.patrikstar.plaza.feature.chat.contract

import kotlinx.serialization.Serializable

@Serializable
public data class AddPersonRequest(val email: String)

@Serializable
public data class ConversationsResponse(val conversations: List<ConversationResponse>)

/**
 * A conversation as the caller sees it.
 *
 * @property version of its latest change.
 * @property myReadUpTo the [MessageResponse.sentAt] up to which I have read; `0`: nothing yet.
 * @property theirReadUpTo the same for [person].
 */
@Serializable
public data class ConversationResponse(
    val id: String,
    val person: PersonResponse,
    val version: Long,
    val myReadUpTo: Long,
    val theirReadUpTo: Long,
)

/** @property email `null` unless the caller has added them by it: nobody else is told (ADR-050). */
@Serializable
public data class PersonResponse(val id: String, val name: String, val email: String? = null)

/** @property hasMore ask again after the last message's [MessageResponse.version]; if not, after the conversation's. */
@Serializable
public data class ChangesResponse(
    val conversation: ConversationResponse,
    val messages: List<MessageResponse>,
    val hasMore: Boolean,
)

/**
 * A message as it is now.
 *
 * @property text empty once deleted, and for a transfer.
 * @property sentAt the server's time in epoch milliseconds. Different for every message of a conversation, so it is
 *   their order too.
 * @property version of the conversation when the message last changed.
 * @property transferId money that [senderId] has sent or asked for: the transfer in `TransfersApi`. The server writes
 *   such a message itself; it can't be edited or deleted.
 */
@Serializable
public data class MessageResponse(
    val id: String,
    val senderId: String,
    val text: String,
    val sentAt: Long,
    val version: Long,
    val replyToId: String? = null,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val reactions: List<ReactionResponse> = emptyList(),
    val transferId: String? = null,
)

@Serializable
public data class ReactionResponse(val userId: String, val emoji: String)

/** @property replyToId the message it answers; kept from the first time the message is sent. */
@Serializable
public data class MessageRequest(val text: String, val replyToId: String? = null)

/** @property emoji `null` takes the reaction back. */
@Serializable
public data class ReactionRequest(val emoji: String? = null)

/** @property upTo the [MessageResponse.sentAt] of the newest message I have seen. */
@Serializable
public data class ReadRequest(val upTo: Long)
