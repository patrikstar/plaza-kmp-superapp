package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * The session file's schema (ADR-028, the format rules of ADR-025): field numbers are the format, never reused or
 * renumbered, every field has a default. An empty [email] is "signed out", which is also what a fresh install reads.
 * Tokens join it with the server (M6), and then the file is encrypted.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class StoredSession(
    @ProtoNumber(1) val email: String = "",
) {
    fun toSession(): Session? = email.takeIf { it.isNotEmpty() }?.let(::Session)

    companion object {
        val SignedOut = StoredSession()
    }
}

internal fun Session.toStored(): StoredSession = StoredSession(email = email)
