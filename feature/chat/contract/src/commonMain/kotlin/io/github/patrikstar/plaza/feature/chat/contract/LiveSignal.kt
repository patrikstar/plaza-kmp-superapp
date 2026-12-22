package io.github.patrikstar.plaza.feature.chat.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * What goes through the WebSocket at [ChatApi.LIVE_PATH], one JSON object in a text frame. It carries no messages, only
 * that there is something to ask for: a lost signal loses nothing, the next request brings it all (ADR-035).
 */
@Serializable
public sealed interface LiveSignal {

    /** From the server, first of all: every change from now on is signalled, so now is the time to ask for the rest. */
    @Serializable
    @SerialName("connected")
    public data object Connected : LiveSignal

    /** From the server: the conversation is at [version] now. */
    @Serializable
    @SerialName("changed")
    public data class Changed(val conversationId: String, val version: Long) : LiveSignal

    /** From an app: I am writing. From the server: the other person is. Repeated while it goes on. */
    @Serializable
    @SerialName("typing")
    public data class Typing(val conversationId: String) : LiveSignal

    public fun encode(): String = json.encodeToString(serializer(), this)

    public companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** `null` for what this version doesn't know: a newer other side may say more. */
        public fun decode(text: String): LiveSignal? = try {
            json.decodeFromString(serializer(), text)
        } catch (_: SerializationException) {
            null
        }
    }
}
