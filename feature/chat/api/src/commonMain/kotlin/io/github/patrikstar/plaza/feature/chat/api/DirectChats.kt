package io.github.patrikstar.plaza.feature.chat.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome

/**
 * Writing to a person another feature knows by their id, not by an email (ADR-050). Neither side learns the other's email
 * this way, and the other person hears of it from the first message.
 */
public interface DirectChats {
    /**
     * The id of my conversation with this person, for [ChatRoute.Conversation]; the same one every time. Needs the network
     * only the first time. Fails with [PERSON_NOT_FOUND].
     */
    public suspend fun open(personId: String): Outcome<String>

    public companion object {
        /** They have no account, or have deleted it. */
        public const val PERSON_NOT_FOUND: String = "chat.person.not_found"
    }
}
